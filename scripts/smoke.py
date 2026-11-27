"""Vérification réelle de la stack : python3 scripts/smoke.py (stdlib uniquement)."""
import base64
import json
import time
import urllib.error
import urllib.parse
import urllib.request

KC = 'http://localhost:8080'
API = 'http://localhost:4200'

def request(url, form=None, token=None):
    headers = {'Authorization': 'Bearer ' + token} if token else {}
    data = urllib.parse.urlencode(form).encode() if form else None
    req = urllib.request.Request(url, data=data, headers=headers)
    try:
        with urllib.request.urlopen(req, timeout=10) as res:
            body = res.read().decode()
            return res.status, json.loads(body) if body.startswith(('{', '[')) else body
    except urllib.error.HTTPError as error:
        return error.code, error.read().decode()

def token(**form):
    status, result = request(KC + '/realms/bdcc/protocol/openid-connect/token', form)
    assert status == 200, f'Obtention du token : HTTP {status}'
    return result

def claims(jwt):
    payload = jwt.split('.')[1]
    return json.loads(base64.urlsafe_b64decode(payload + '=' * (-len(payload) % 4)))

def expect(path, status, jwt=None):
    actual, body = request(API + path, token=jwt)
    assert actual == status, f'{path} : attendu {status}, reçu {actual}'
    return body

def main():
    for attempt in range(90):
        try:
            status, _ = request(KC + '/realms/bdcc/.well-known/openid-configuration')
            api_status, _ = request(API + '/api/products')
            if status == 200 and api_status == 401:
                break
        except (OSError, urllib.error.URLError):
            pass
        time.sleep(2)
    else:
        raise SystemExit('Stack indisponible après 180 s : vérifier docker compose logs.')
    client = dict(client_id='app-test', client_secret='app-test-secret-lab-only')
    user1 = token(grant_type='password', username='user1', password='1234', **client)
    access = user1['access_token']
    c = claims(access)
    assert c['iss'] == KC + '/realms/bdcc'
    assert 'microservices' in ([c['aud']] if isinstance(c['aud'], str) else c['aud'])
    assert c['exp'] > c['iat'] and 'USER' in c['realm_access']['roles']
    for endpoint in ('products', 'customers'):
        expect('/api/' + endpoint, 401)
        assert len(expect('/api/' + endpoint, 200, access)) == 2
        expect('/api/' + endpoint + '/admin', 403, access)
    # Modifier la signature doit faire échouer la validation cryptographique.
    parts = access.split('.')
    parts[2] = ('A' if parts[2][0] != 'A' else 'B') + parts[2][1:]
    expect('/api/products', 401, '.'.join(parts))
    refreshed = token(grant_type='refresh_token', refresh_token=user1['refresh_token'], **client)
    expect('/api/products', 200, refreshed['access_token'])
    status, _ = request(KC + '/realms/bdcc/protocol/openid-connect/token', dict(grant_type='refresh_token', refresh_token=user1['refresh_token'], **client))
    assert status == 400, 'Ancien refresh token réutilisable malgré la rotation'
    user2 = token(grant_type='password', username='user2', password='1234', **client)
    for endpoint in ('products', 'customers'):
        expect('/api/' + endpoint + '/admin', 200, user2['access_token'])
    machine = token(grant_type='client_credentials', client_id='app-test', client_secret='app-test-secret-lab-only')
    expect('/api/products', 200, machine['access_token'])
    expect('/api/products/admin', 403, machine['access_token'])
    # admin-cli n’a pas le mapper microservices : un JWT signé sans la bonne audience est refusé.
    other = token(grant_type='password', client_id='admin-cli', username='user1', password='1234')
    expect('/api/products', 401, other['access_token'])
    status, _ = request(KC + '/realms/bdcc/protocol/openid-connect/token', dict(grant_type='password', username='user1', password='wrong', **client))
    assert status in (400, 401)
    status, _ = request(KC + '/realms/bdcc/protocol/openid-connect/token', dict(grant_type='password', client_id='app-test', username='user1', password='1234'))
    assert status == 401, 'Client confidentiel accepté sans secret'
    assert '<app-root>' in expect('/', 200)
    print('OK — 2 API, 401/403/200, signature, audience, refresh + rotation, client credentials, frontend servi.')

if __name__ == '__main__':
    main()
