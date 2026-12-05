"""Prepare only the isolated test patient's contact; never enqueue a call.

Run --save-confirmed-consent only after the recipient explicitly confirms ownership
and consent. The admin audit records that user declaration, not a telephone OTP.
"""
import argparse
import base64
import json
import re
from pathlib import Path
from urllib.request import Request, build_opener, HTTPRedirectHandler
from urllib.error import HTTPError, URLError

ROOT = Path(__file__).resolve().parents[1]
BASE = 'http://127.0.0.1:5003'


class NoRedirect(HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return None


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--recipient', required=True)
    parser.add_argument('--save-confirmed-consent', action='store_true', required=True)
    args = parser.parse_args()
    if not re.fullmatch(r'\+91[0-9]{10}', args.recipient):
        raise SystemExit('This test setup expects an Indian recipient in E.164 format.')
    values = {}
    for line in (ROOT / '.local-runtime/twilio-trial.env').read_text(encoding='utf-8-sig').splitlines():
        if re.match(r'^[A-Z_]+=', line):
            key, value = line.split('=', 1)
            values[key] = value.strip().strip('\"\'')
    if values.get('VOICE_CALLING_ENABLED') != 'false':
        raise SystemExit('Calling must remain disabled.')
    opener = build_opener(NoRedirect())

    def request(url, method='GET', body=None, token=None, basic=None):
        headers = {'Content-Type': 'application/json'}
        if token:
            headers['Authorization'] = 'Bearer ' + token
        if basic:
            headers['Authorization'] = 'Basic ' + basic
        data = None if body is None else json.dumps(body).encode()
        with opener.open(Request(url, data=data, headers=headers, method=method), timeout=20) as response:
            raw = response.read(1048576)
            return json.loads(raw) if raw else None

    def login(role):
        return request(BASE + '/api/auth/login', 'POST', {
            'email': f'voice.{role}@example.test', 'password': 'VoiceDemo2026!'})

    report = {'calls_placed': 0, 'recipient_suffix': args.recipient[-4:]}
    try:
        patient = login('patient')
        token = patient['token']
        overview = request(BASE + '/api/voice', token=token)
        if overview.get('callingEnabled') is not False or overview.get('mode') != 'twilio':
            raise ValueError('Connection-only backend required')
        admin = login('admin')['token']
        # Keep the database kill switch off as well as the launcher setting.
        request(BASE + '/api/voice/control', 'POST', {'enabled': False}, admin)
        saved = request(BASE + '/api/voice/preferences', 'PUT', {
            'phone': args.recipient, 'language': 'en', 'timezone': 'Asia/Kolkata',
            'windowStart': '09:00', 'windowEnd': '18:00', 'consent': True}, token)
        patient_id = patient['user']['patientId']
        if saved['patientId'] != patient_id:
            raise ValueError('Patient mismatch')
        request(BASE + f'/api/voice/patients/{patient_id}/verify', 'POST', {
            'value': 'Synthetic test only: recipient explicitly declared ownership and consent in setup chat 2026-12-05; prior Console verification user-confirmed.'}, admin)
        pref = request(BASE + '/api/voice/preferences', token=token)
        report['contact_saved_and_consented'] = pref.get('phone') == args.recipient and pref.get('consent') is True
        report['verification_method'] = pref.get('verificationMethod')
        report['verification_evidence'] = 'USER_DECLARATION_RECORDED_VIA_TEST_ADMIN; NOT_INDEPENDENT_OTP'
        report['language'] = pref.get('language')
        report['calling_window_ist'] = '09:00-18:00'
        profile = patient['user'].get('patientProfile') or {}
        report['synthetic_location_complete'] = all(profile.get(k) for k in ('state', 'district', 'taluka', 'village'))
        report['calling_disabled'] = request(BASE + '/api/voice', token=token).get('callingEnabled') is False
        basic = base64.b64encode((values['TWILIO_ACCOUNT_SID'] + ':' + values['TWILIO_AUTH_TOKEN']).encode()).decode()
        try:
            geo = request('https://voice.twilio.com/v1/DialingPermissions/Countries/IN', basic=basic)
            report['india_low_risk_dialing_enabled'] = geo.get('low_risk_numbers_enabled')
        except HTTPError as error:
            report['india_permission_check_http_status'] = error.code
        report['live_call_authorized'] = False
        report['custom_url_and_sender_delivery'] = 'STEP_16_NOT_TESTED'
    except (HTTPError, URLError, OSError, ValueError, KeyError, TypeError):
        report['error'] = 'SETUP_CHECK_FAILED; inspect local service readiness without printing credentials'
    rendered = json.dumps(report, indent=2)
    (ROOT / '.local-runtime/twilio-test-patient-report.json').write_text(rendered + '\n', encoding='utf-8')
    print(rendered)
    return 1 if 'error' in report else 0


if __name__ == '__main__':
    raise SystemExit(main())
