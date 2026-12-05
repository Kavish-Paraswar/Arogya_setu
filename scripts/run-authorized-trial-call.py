"""Execute one explicitly authorized call; never retry a failed submission."""
import argparse
import json
import time
from pathlib import Path
from urllib.request import Request, build_opener, HTTPRedirectHandler

ROOT = Path(__file__).resolve().parents[1]
BASE = 'http://127.0.0.1:5003'


class NoRedirect(HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return None


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--authorized-recipient', required=True)
    args = parser.parse_args()
    opener = build_opener(NoRedirect())

    def api(path, token=None, method='GET', body=None):
        headers = {'Content-Type': 'application/json'}
        if token:
            headers['Authorization'] = 'Bearer ' + token
        data = None if body is None else json.dumps(body).encode()
        with opener.open(Request(BASE + path, data=data, headers=headers, method=method), timeout=15) as response:
            raw = response.read(1048576)
            return json.loads(raw) if raw else None

    def login(role):
        return api('/api/auth/login', method='POST', body={
            'email': f'voice.{role}@example.test', 'password': 'VoiceDemo2026!'})['token']

    admin = login('admin')
    patient = login('patient')
    overview = api('/api/voice', admin)
    pref = api('/api/voice/preferences', patient)
    if overview['callingEnabled'] or overview['mode'] != 'twilio' or overview['dailyLimit'] != 1:
        raise SystemExit('Unexpected test mode/control/limit; no call requested.')
    if pref['phone'] != args.authorized_recipient or not pref['consent'] or pref['verificationMethod'] != 'STAFF_ATTESTED':
        raise SystemExit('Recipient eligibility mismatch; no call requested.')
    if any(j['state'] in ('PENDING', 'RETRY_SCHEDULED', 'CLAIMED', 'DISPATCHING', 'IN_PROGRESS', 'DISPATCH_UNKNOWN') for j in overview['jobs']):
        raise SystemExit('Existing active jobs; no call requested.')
    report = {'request_count': 0, 'automatic_retries': 0}
    try:
        api('/api/voice/control', admin, 'POST', {'enabled': True})
        result = api('/api/voice/self-service', patient, 'POST', {})
        report['request_count'] = 1
        report['job_id'] = result['jobId']
        # Display once for the recipient, never write the code in the report.
        print(json.dumps({'verification_code': result['verificationCode'], 'job_id': result['jobId']}), flush=True)
        previous = None
        deadline = time.monotonic() + 260
        while time.monotonic() < deadline:
            view = api('/api/voice/self-service/' + str(result['jobId']), patient)
            state = {k: view.get(k) for k in ('jobState', 'state', 'verified', 'ended', 'step')}
            report['last_state'] = state
            if state != previous:
                print(json.dumps(state), flush=True)
                previous = state
            if view['ended'] or view['jobState'] == 'DISPATCH_UNKNOWN':
                break
            time.sleep(3)
        report['jobs'] = [j for j in api('/api/voice', patient)['jobs'] if j['id'] == result['jobId']]
    except Exception as error:
        report['error_type'] = type(error).__name__
        report['http_status'] = getattr(error, 'code', None)
    finally:
        try:
            api('/api/voice/control', admin, 'POST', {'enabled': False})
            report['calling_disabled'] = api('/api/voice', admin)['callingEnabled'] is False
        except Exception:
            report['calling_disabled'] = 'UNCONFIRMED_REQUIRES_IMMEDIATE_OPERATOR_CHECK'
        (ROOT / '.local-runtime/step16-call-report.json').write_text(json.dumps(report, indent=2, default=str), encoding='utf-8')
        print(json.dumps(report, default=str), flush=True)


if __name__ == '__main__':
    main()
