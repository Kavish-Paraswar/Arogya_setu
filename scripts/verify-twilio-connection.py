"""Test our own HTTPS webhook routing/signatures without using Twilio's Calls API.

Uses a random unknown correlation and synthetic CallSid; no attempt is created.
The real Auth Token stays local and is used only to compute the request signature.
"""
import base64
import hashlib
import hmac
import json
import re
import uuid
from pathlib import Path
from urllib.error import HTTPError, URLError
from urllib.parse import urlencode
from urllib.request import Request, build_opener, HTTPRedirectHandler

ROOT = Path(__file__).resolve().parents[1]


class NoRedirect(HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return None


def main():
    values = {}
    for line in (ROOT / '.local-runtime/twilio-trial.env').read_text(encoding='utf-8-sig').splitlines():
        if re.match(r'^[A-Z_]+=', line):
            key, value = line.split('=', 1)
            values[key] = value.strip().strip('\"\'')
    public = values.get('PUBLIC_BASE_URL', '')
    if not re.fullmatch(r'https://[a-zA-Z0-9.-]+', public) or values.get('VOICE_CALLING_ENABLED') != 'false':
        raise SystemExit('Connection probe requires a configured HTTPS URL and calling disabled.')
    opener = build_opener(NoRedirect())

    def request(url, method='GET', data=None, headers=None):
        req = Request(url, data=data, headers=headers or {}, method=method)
        try:
            with opener.open(req, timeout=15) as response:
                return response.status, response.read(1048576).decode('utf-8', 'replace')
        except HTTPError as error:
            return error.code, error.read(4096).decode('utf-8', 'replace')

    checks = {}
    try:
        status, _ = request('http://127.0.0.1:5003/health')
        checks['local_backend_healthy'] = status == 200
        # Check the running setting as well as the saved file. Credentials are synthetic.
        status, body = request('http://127.0.0.1:5003/api/auth/login', 'POST',
                               json.dumps({'email': 'voice.patient@example.test', 'password': 'VoiceDemo2026!'}).encode(),
                               {'Content-Type': 'application/json'})
        if status != 200:
            raise ValueError('Synthetic login unavailable')
        session = json.loads(body)['token']
        status, body = request('http://127.0.0.1:5003/api/voice', headers={'Authorization': 'Bearer ' + session})
        overview = json.loads(body)
        checks['running_provider_twilio'] = status == 200 and overview.get('mode') == 'twilio'
        checks['running_calling_disabled'] = overview.get('callingEnabled') is False
        if not checks['running_calling_disabled']:
            raise ValueError('Calling must be disabled')
        for path, method in [('/health', 'GET'), ('/api/auth/login', 'POST'), ('/api/voice-agent/connect', 'POST'), ('/api/webhooks/twilio/voice', 'GET')]:
            status, _ = request(public + path, method, b'' if method == 'POST' else None)
            checks['edge_blocks_' + method + '_' + path] = status == 404
        for endpoint in ('voice', 'gather', 'status'):
            url = public + '/api/webhooks/twilio/' + endpoint + '?correlation=probe-' + uuid.uuid4().hex
            if endpoint == 'gather':
                url += '&step=0'
            form = {'AccountSid': values['TWILIO_ACCOUNT_SID'], 'CallSid': 'CA' + '0' * 32}
            if endpoint == 'status':
                form['CallStatus'] = 'completed'
            data = urlencode(form).encode()
            headers = {'Content-Type': 'application/x-www-form-urlencoded'}
            status, body = request(url, 'POST', data, headers)
            checks[endpoint + '_unsigned_rejected'] = status == 403 and json.loads(body).get('message') == 'Invalid provider signature'
            signature_base = url + ''.join(key + form[key] for key in sorted(form))
            signature = base64.b64encode(hmac.new(values['TWILIO_AUTH_TOKEN'].encode(), signature_base.encode(), hashlib.sha1).digest()).decode()
            status, body = request(url, 'POST', data, dict(headers, **{'X-Twilio-Signature': signature}))
            checks[endpoint + '_signature_accepted_unknown_call_rejected'] = status == 403 and json.loads(body).get('message') == 'Unknown call'
        report = {'checks': checks, 'passed': all(checks.values()), 'calls_placed': 0,
                  'live_provider_call_delivery': 'NOT_TESTED', 'test_type': 'self-signed HTTPS requests to our own backend'}
    except (URLError, OSError, ValueError, KeyError, TypeError):
        report = {'checks': checks, 'passed': False, 'calls_placed': 0, 'error': 'CONNECTION_OR_READINESS_CHECK_FAILED'}
    rendered = json.dumps(report, indent=2)
    (ROOT / '.local-runtime/twilio-connection-report.json').write_text(rendered + '\n', encoding='utf-8')
    print(rendered)
    return 0 if report['passed'] else 1


if __name__ == '__main__':
    raise SystemExit(main())
