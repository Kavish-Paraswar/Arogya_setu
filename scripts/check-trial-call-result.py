"""Read-only provider diagnostics for the authorized trial attempt. No retry."""
import base64
import json
from pathlib import Path
from urllib.request import Request, build_opener, HTTPRedirectHandler
from urllib.error import HTTPError, URLError
from urllib.parse import urlencode

ROOT = Path(__file__).resolve().parents[1]
values = {}
for line in (ROOT / '.local-runtime/twilio-trial.env').read_text(encoding='utf-8-sig').splitlines():
    if '=' in line and not line.startswith('#'):
        key, value = line.split('=', 1)
        values[key] = value.strip().strip('\"\'')

class NoRedirect(HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return None

opener = build_opener(NoRedirect())
basic = base64.b64encode((values['TWILIO_ACCOUNT_SID'] + ':' + values['TWILIO_AUTH_TOKEN']).encode()).decode()
report = {}
targets = {
    'calls': 'https://api.twilio.com/2010-04-01/Accounts/' + values['TWILIO_ACCOUNT_SID'] + '/Calls.json?' + urlencode({'StartTime>': '2026-12-05', 'PageSize': 20}),
    'alerts': 'https://monitor.twilio.com/v1/Alerts?' + urlencode({'StartDate': '2026-12-05T07:10:00Z', 'PageSize': 20}),
}
for label, url in targets.items():
    try:
        with opener.open(Request(url, headers={'Authorization': 'Basic ' + basic}), timeout=20) as response:
            data = json.load(response)
        if label == 'calls':
            report[label] = [{k: item.get(k) for k in ('status', 'direction', 'start_time', 'duration')} for item in data.get('calls', [])]
        else:
            report[label] = [{k: item.get(k) for k in ('error_code', 'date_created', 'log_level')} for item in data.get('alerts', [])]
    except HTTPError as error:
        report[label + '_http_status'] = error.code
        try:
            report[label + '_error_code'] = json.load(error).get('code')
        except Exception:
            pass
    except (URLError, OSError):
        report[label + '_error'] = 'NETWORK_ERROR'
(ROOT / '.local-runtime/step16-provider-report.json').write_text(json.dumps(report, indent=2), encoding='utf-8')
print(json.dumps(report, indent=2))
