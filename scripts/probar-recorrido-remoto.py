import argparse,json,secrets,subprocess,urllib.request,urllib.error,urllib.parse,re
from pathlib import Path
p=Path(__file__).resolve().parent.parent
parser=argparse.ArgumentParser(description="Crea dos cuentas temporales, prueba el recorrido remoto y elimina sus datos.")
parser.add_argument("--cli",default="supabase")
cli=parser.parse_args().cli
config=json.loads((p/'app/google-services.json').read_text())
key=config['client'][0]['api_key'][0]['current_key']
props=dict(l.split('=',1) for l in (p/'local.properties').read_text().splitlines() if '=' in l and not l.startswith('#'))
base=props['SUPABASE_URL']; public=props['SUPABASE_PUBLISHABLE_KEY']
accounts=[]
def call(url,method='GET',data=None,headers=None,form=False):
 h=dict(headers or {})
 if data is not None:
  h['Content-Type']='application/x-www-form-urlencoded' if form else 'application/json'
  data=(urllib.parse.urlencode(data) if form else json.dumps(data)).encode()
 req=urllib.request.Request(url,data=data,method=method,headers=h)
 try:
  with urllib.request.urlopen(req,timeout=30) as r: raw=r.read(); status=r.status
 except urllib.error.HTTPError as e: raw=e.read(); status=e.code
 try: obj=json.loads(raw) if raw else None
 except ValueError: obj=None
 return status,obj

def firebase(action,data): return call('https://identitytoolkit.googleapis.com/v1/accounts:'+action+'?key='+key,'POST',data)
def headers(token): return {'apikey':public,'Authorization':'Bearer '+token}
def check(ok,label):
 if not ok: raise RuntimeError('FALLO: '+label)
 print('OK:',label,flush=True)
try:
 for i in range(2):
  email='capstone-prueba-'+secrets.token_hex(8)+'@example.com'; password=secrets.token_urlsafe(24)
  status,a=firebase('signUp',{'email':email,'password':password,'returnSecureToken':True})
  check(status==200,'registro Firebase cuenta '+str(i+1))
  a.update(email=email,password=password);accounts.append(a)
  status,_=call(base+'/functions/v1/firebase-access','POST',{},headers(a['idToken']))
  check(status==200,'función autoriza identidad '+str(i+1))
  status,r=call('https://securetoken.googleapis.com/v1/token?key='+key,'POST',{'grant_type':'refresh_token','refresh_token':a['refreshToken']},form=True)
  check(status==200,'renovación de token '+str(i+1));a['idToken']=r['id_token']
  status,_=call(base+'/rest/v1/perfiles','POST',{'firebase_uid':a['localId'],'nombre':'Prueba '+str(i+1)},headers(a['idToken']))
  check(status==201,'creación del perfil '+str(i+1))
 a,b=accounts
 status,rows=call(base+'/rest/v1/perfiles?select=firebase_uid,nombre',headers=headers(a['idToken']))
 check(status==200 and len(rows)==1 and rows[0]['firebase_uid']==a['localId'],'A solo ve su perfil')
 status,_=call(base+'/rest/v1/perfiles','POST',{'firebase_uid':b['localId'],'nombre':'Intento ajeno'},headers(a['idToken']))
 check(status in (401,403),'A no puede crear un perfil a nombre de B')
 status,_=call(base+'/rest/v1/perfiles?firebase_uid=eq.'+b['localId'],'PATCH',{'nombre':'Intento ajeno'},headers(a['idToken']))
 status,rows=call(base+'/rest/v1/perfiles?select=nombre',headers=headers(b['idToken']))
 check(status==200 and rows[0]['nombre']=='Prueba 2','A no puede modificar el perfil de B')
 status,_=call(base+'/rest/v1/perfiles?firebase_uid=eq.'+a['localId'],'PATCH',{'nombre':'Nombre actualizado'},headers(a['idToken']))
 check(status==204,'edición del nombre propio')
 status,login=firebase('signInWithPassword',{'email':a['email'],'password':a['password'],'returnSecureToken':True})
 check(status==200,'inicio de sesión independiente del registro')
 status,rows=call(base+'/rest/v1/perfiles?select=nombre',headers=headers(login['idToken']))
 check(status==200 and rows[0]['nombre']=='Nombre actualizado','nueva sesión recupera el nombre guardado')
 status,_=call(base+'/rest/v1/perfiles?select=nombre',headers={'apikey':public})
 check(status in (401,403),'acceso anónimo rechazado')
 status,_=call(base+'/rest/v1/perfiles?firebase_uid=eq.'+a['localId'],'PATCH',{'nombre':'   '},headers(a['idToken']))
 check(status==400,'nombre vacío rechazado por la base')
 # A retry after a lost response gets a conflict, then reads the existing profile.
 status,_=call(base+'/rest/v1/perfiles','POST',{'firebase_uid':a['localId'],'nombre':'Reintento'},headers(a['idToken']))
 check(status==409,'reintento no duplica el perfil')
 print('RECORRIDO REMOTO APROBADO',flush=True)
finally:
 if accounts:
  ids=[a['localId'] for a in accounts]
  assert all(re.fullmatch(r'[A-Za-z0-9_-]+',uid) for uid in ids)
  sql='delete from public.perfiles where firebase_uid in ('+','.join("'"+uid+"'" for uid in ids)+');'
  result=subprocess.run([str(cli),'db','query','--linked','--project-ref','obqvmdvrxhgdijktvfqz',sql],capture_output=True,text=True)
  print('Limpieza perfiles:', 'OK' if result.returncode==0 else 'PENDIENTE',flush=True)
  for a in accounts:
   status,_=firebase('delete',{'idToken':a['idToken']})
   print('Limpieza cuenta de prueba:',status,flush=True)
