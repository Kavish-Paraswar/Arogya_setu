"""Read-only provider diagnostics for the authorized trial attempt. No retry."""
import base64
import json
import argparse
import re
import subprocess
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
parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('--job-id', type=int)
args = parser.parse_args()
targets = {
    'calls': 'https://api.twilio.com/2010-04-01/Accounts/' + values['TWILIO_ACCOUNT_SID'] + '/Calls.json?' + urlencode({'StartTime>': '2026-12-05', 'PageSize': 20}),
    'alerts': 'https://monitor.twilio.com/v1/Alerts?' + urlencode({'StartDate': '2026-12-05T07:10:00Z', 'PageSize': 20}),
}
if args.job_id:
    result = subprocess.run([r'C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe', '--protocol=TCP', '--host=127.0.0.1', '--port=13307', '--user=root', '--batch', '--skip-column-names', 'voice_agent_demo', '-e',
        f'SELECT provider_call_sid FROM voice_attempts WHERE job_id={args.job_id} ORDER BY id DESC LIMIT 1'], capture_output=True, text=True, check=True)
    sid = result.stdout.strip()
    if not re.fullmatch(r'CA[0-9a-fA-F]{32}', sid):
        raise SystemExit('No confirmed provider call ID for this job.')
    base = 'https://api.twilio.com/2010-04-01/Accounts/' + values['TWILIO_ACCOUNT_SID'] + '/Calls/' + sid
    targets = {'call': base + '.json', 'notifications': base + '/Notifications.json?PageSize=20'}
for label, url in targets.items():
    try:
        with opener.open(Request(url, headers={'Authorization': 'Basic ' + basic}), timeout=20) as response:
            data = json.load(response)
        if label == 'call':
            report[label] = {k: data.get(k) for k in ('status','direction','start_time','end_time','duration')}
        elif label == 'notifications':
            report[label] = [{k: item.get(k) for k in ('error_code','date_created','log')} for item in data.get('notifications', [])]
        elif label == 'calls':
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
(ROOT / (f'.local-runtime/step16-provider-job-{args.job_id}.json' if args.job_id else '.local-runtime/step16-provider-report.json')).write_text(json.dumps(report, indent=2), encoding='utf-8')
print(json.dumps(report, indent=2))
