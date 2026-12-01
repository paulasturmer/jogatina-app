#!/usr/bin/env python3
"""Publica o teste cego de vinhos em produção no Vercel pela API REST.

Uso:  python3 teste-cego-vinhos/deploy-vercel.py
Token: VERCEL_TOKEN (nas sessões Claude Code o proxy injeta o token salvo para api.vercel.com).
Usa a API REST porque a CLI do Vercel exige um token de usuário e o token salvo é de time.
"""
import json, os, sys, time, urllib.request, urllib.error

TEAM = 'team_ycNrsx7WeeqSldGwjblFQ7lu'
PROJECT = 'prj_5SOyebaRvEzp4ZdUxtYflObJu2Gt'  # projeto "jogatina-app"
ROOT = os.path.dirname(os.path.abspath(__file__))
TOKEN = os.environ.get('VERCEL_TOKEN', 'proxy-injected')


def call(method, path, body=None):
    sep = '&' if '?' in path else '?'
    req = urllib.request.Request(
        f'https://api.vercel.com{path}{sep}teamId={TEAM}', method=method,
        data=json.dumps(body).encode() if body is not None else None,
        headers={'Authorization': f'Bearer {TOKEN}', 'Content-Type': 'application/json'})
    try:
        return json.load(urllib.request.urlopen(req))
    except urllib.error.HTTPError as e:
        sys.exit(f'Erro {e.code}: {e.read().decode()[:500]}')


project = call('GET', f'/v9/projects/{PROJECT}')
prefix = (project.get('rootDirectory') or '').strip('/')  # se o projeto tiver Root Directory, os arquivos vão dentro dela

files = []
for d, dirs, fs in os.walk(ROOT):
    dirs[:] = [x for x in dirs if x not in ('data', 'node_modules') and not x.startswith('.')]
    for f in fs:
        if f.endswith(('.md', '.py')) or f.startswith('.'):
            continue
        rel = os.path.relpath(os.path.join(d, f), ROOT)
        files.append({'file': f'{prefix}/{rel}' if prefix else rel,
                      'data': open(os.path.join(d, f), encoding='utf-8').read()})

dep = call('POST', '/v13/deployments?skipAutoDetectionConfirmation=1', {
    'name': project['name'], 'project': PROJECT, 'target': 'production', 'files': files,
    'projectSettings': {'framework': None, 'buildCommand': None, 'installCommand': None},
})
print('Deploy', dep['id'], '→ https://' + dep['url'])
for _ in range(60):
    state = call('GET', f"/v13/deployments/{dep['id']}")
    if state.get('readyState') in ('READY', 'ERROR', 'CANCELED'):
        break
    time.sleep(5)
print('Estado:', state.get('readyState'), state.get('errorMessage') or '')
print('Produção:', ', '.join('https://' + a for a in state.get('alias', [])))
sys.exit(0 if state.get('readyState') == 'READY' else 1)
