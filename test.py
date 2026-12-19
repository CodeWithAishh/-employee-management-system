"""Integration tests. Run with python3 test.py while port 8081 is free."""
import json
import shutil
import subprocess
import tempfile
from urllib.request import Request, urlopen
from urllib.parse import urlencode
from urllib.error import HTTPError

url = 'http://127.0.0.1:8081/api/employees'

def start(folder):
    server = subprocess.Popen(['java','Directory.java'], cwd=folder,stdout=subprocess.PIPE,text=True)
    if 'Open http' not in server.stdout.readline():
        raise RuntimeError('Stop any server on port 8081 first.')
    return server

def call(method='GET', suffix='', data=None, expected=200):
    body = urlencode(data).encode() if data else None
    req = Request(url+suffix, body, {'X-Directory':'1'}, method=method)
    try:
        with urlopen(req,timeout=5) as response:
            assert response.status == expected
            if method == 'GET':
                return json.load(response)
    except HTTPError as error:
        assert error.code == expected, error

with tempfile.TemporaryDirectory() as folder:
    for file in ['Directory.java','index.html','sample.tsv']:
        shutil.copy(file,folder)
    server = start(folder)
    try:
        assert b'Employee directory' in urlopen('http://127.0.0.1:8081/').read()
        assert len(call()) == 5
        person = dict(name='Test User',email='test@example.com',department='QA',role='Tester',status='Active')
        call('POST',data={**person,'email':'bad'},expected=400)
        call('POST',data=person,expected=201)
        call('POST',data=person,expected=409)
        key = '/'+call()[-1]['id']
        person['role']='Lead Tester'
        call('PUT',key,person)
        server.terminate()
        server.wait()
        server = start(folder)
        assert call()[-1]['role']=='Lead Tester'
        call('DELETE',key)
        assert len(call()) == 5
        call('DELETE',key,expected=404)
        print('PASS: homepage, create, validation, duplicate email, edit, restart, delete, missing record')
    finally:
        server.terminate()
        server.wait()
