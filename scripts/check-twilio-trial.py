"""Read-only trial readiness. Never prints credentials or places calls.

Offline by default. --online performs GETs only against api.twilio.com using the
private local setup file. Output contains account status/capability flags only.
"""
import argparse
import base64
import json
import re
from pathlib import Path
from urllib.error import HTTPError, URLError
from urllib.parse import urlencode
from urllib.request import Request, build_opener, HTTPRedirectHandler

ROOT = Path(__file__).resolve().parents[1]


class NoRedirect(HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return None


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--online', action='store_true')
    args = parser.parse_args()
    path = ROOT / '.local-runtime/twilio-trial.env'
    values = {}
    if path.exists():
        for line in path.read_text(encoding='utf-8-sig').splitlines():
            if line.strip() and not line.lstrip().startswith('#') and '=' in line:
                key, value = line.split('=', 1)
                values[key.strip()] = value.strip().strip('\"\'')
    sid = values.get('TWILIO_ACCOUNT_SID', '')
    token = values.get('TWILIO_AUTH_TOKEN', '')
    number = values.get('TWILIO_FROM_NUMBER', '')
    report = {
        'sid_format_valid': bool(re.fullmatch(r'AC[0-9a-fA-F]{32}', sid)),
        'auth_token_present': bool(token),
        'caller_format_valid': bool(re.fullmatch(r'\+[1-9][0-9]{7,14}', number)),
        'calling_disabled': values.get('VOICE_CALLING_ENABLED') == 'false',
        'public_url_present': bool(values.get('PUBLIC_BASE_URL')),
        'online_check': 'NOT_RUN',
        'calls_placed': 0,
    }
    exit_code = 0
    if args.online and all(report[k] for k in ('sid_format_valid', 'auth_token_present', 'caller_format_valid', 'calling_disabled')):
        authorization = 'Basic ' + base64.b64encode(f'{sid}:{token}'.encode()).decode()
        opener = build_opener(NoRedirect())

        def get(suffix):
            request = Request(f'https://api.twilio.com/2010-04-01/Accounts/{sid}{suffix}',
                              headers={'Authorization': authorization}, method='GET')
            with opener.open(request, timeout=20) as response:
                return json.load(response)

        try:
            account = get('.json')
            report['account_type'] = account.get('type')
            report['account_status'] = account.get('status')
            numbers = get('/IncomingPhoneNumbers.json?' + urlencode({'PhoneNumber': number, 'PageSize': 20}))
            matches = [item for item in numbers.get('incoming_phone_numbers', []) if item.get('phone_number') == number]
            report['caller_found_in_owned_numbers'] = bool(matches)
            report['owned_number_voice_capable'] = (
                any(item.get('capabilities', {}).get('voice') is True for item in matches)
                if matches else None
            )
            report['caller_configuration'] = 'OWNED_NUMBER_FOUND' if matches else 'CHECK_CONSOLE_ASSIGNED_TRIAL_NUMBER'
            report['online_check'] = 'READ_ONLY_GETS_PASSED'
            report['custom_call_submission'] = 'NOT_TESTED'
            report['trial_allowance'] = 'CHECK_CONSOLE'
        except HTTPError as error:
            report['online_check'] = 'HTTP_ERROR'
            report['http_status'] = error.code
            exit_code = 1
        except (URLError, TimeoutError, OSError):
            report['online_check'] = 'NETWORK_ERROR'
            exit_code = 2
        except (ValueError, KeyError, TypeError):
            report['online_check'] = 'UNEXPECTED_RESPONSE'
            exit_code = 1
    elif args.online:
        report['online_check'] = 'LOCAL_CONFIGURATION_NOT_READY'
        exit_code = 1
    rendered = json.dumps(report, indent=2)
    print(rendered)
    if path.parent.exists():
        (path.parent / 'twilio-preflight-report.json').write_text(rendered + '\n', encoding='utf-8')
    return exit_code


if __name__ == '__main__':
    raise SystemExit(main())
