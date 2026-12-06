"""Start a hidden ngrok agent with webhook-only ingress; never print credentials."""
import argparse
import json
import os
import re
import shutil
import socket
import subprocess
import time
from pathlib import Path
from urllib.request import urlopen
from urllib.error import URLError

ROOT = Path(__file__).resolve().parents[1]
RUNTIME = ROOT / '.local-runtime'


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--port', type=int, choices=(5001, 5003), default=5003, help='Local backend port (5003 isolated test, 5001 main app).')
    upstream = 'http://127.0.0.1:' + str(parser.parse_args().port)
    private = RUNTIME / 'twilio-trial.env'
    raw = private.read_text(encoding='utf-8-sig')
    values = dict(line.split('=', 1) for line in raw.splitlines() if re.match(r'^[A-Z_]+=', line))
    token = values.get('NGROK_AUTHTOKEN', '').strip().strip('\"\'')
    if not token or values.get('VOICE_CALLING_ENABLED', '').strip() != 'false':
        raise SystemExit('Save the ngrok token locally and keep calling disabled.')
    executable = shutil.which('ngrok')
    if not executable:
        raise SystemExit('ngrok is not on PATH.')
    with socket.socket() as sock:
        if sock.connect_ex(('127.0.0.1', 4041)) == 0:
            raise SystemExit('Port 4041 is already occupied; inspect the existing agent before restarting.')
    config = RUNTIME / 'ngrok-twilio.json'
    config.write_text(json.dumps({'version': '3', 'agent': {
        'web_addr': '127.0.0.1:4041', 'console_ui': False,
        'update_check': False, 'remote_management': False,
    }}), encoding='utf-8')
    env = dict(os.environ, NGROK_AUTHTOKEN=token)
    log_path = RUNTIME / 'ngrok-twilio-private.log'
    with log_path.open('w', encoding='utf-8') as log:
        try:
            process = subprocess.Popen([
                executable, 'http', upstream, '--config', str(config),
                '--traffic-policy-file', str(ROOT / 'scripts/twilio-webhooks-only.json'),
                '--inspect=false', '--log=stdout', '--log-format=json',
            ], env=env, stdout=log, stderr=log,
               creationflags=getattr(subprocess, 'CREATE_NO_WINDOW', 0))
        except OSError:
            raise SystemExit('Windows could not launch ngrok; no token values were displayed.')
    (RUNTIME / 'ngrok-twilio.pid').write_text(str(process.pid), encoding='ascii')
    public = None
    for _ in range(40):
        if process.poll() is not None:
            break
        try:
            with urlopen('http://127.0.0.1:4041/api/tunnels', timeout=1) as response:
                tunnels = json.load(response).get('tunnels', [])
            public = next((t['public_url'] for t in tunnels if t.get('public_url', '').startswith('https://')), None)
            if public:
                break
        except (URLError, OSError, ValueError):
            pass
        time.sleep(1)
    if not public:
        if process.poll() is None:
            process.terminate()
        # Invalid-token diagnostics can echo secrets. Only emit a documented error code.
        codes = sorted(set(re.findall(r'ERR_NGROK_\d+', log_path.read_text(encoding='utf-8', errors='replace'))))
        print(json.dumps({'connected': False, 'error_codes': codes, 'secrets_redacted': True}))
        return 1
    if not re.fullmatch(r'https://[a-zA-Z0-9.-]+', public):
        process.terminate()
        raise SystemExit('Unexpected endpoint format; agent stopped.')
    updated = re.sub(r'(?m)^PUBLIC_BASE_URL=.*$', 'PUBLIC_BASE_URL=' + public, raw)
    private.write_text(updated, encoding='utf-8')
    print(json.dumps({'connected': True, 'public_url': public, 'upstream': upstream,
                      'webhook_only_policy': True, 'request_capture': False, 'calling_enabled': False}, indent=2))
    return 0


if __name__ == '__main__':
    raise SystemExit(main())
