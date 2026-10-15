import json,secrets,subprocess,time,urllib.request,urllib.error,urllib.parse,re
from pathlib import Path
p=Path(__file__).resolve().parents[1]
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

def raw(url, method, data, h):
 try:
  with urllib.request.urlopen(urllib.request.Request(url, data=data, headers=h, method=method), timeout=30) as r: return r.status, r.read()
 except urllib.error.HTTPError as e: return e.code, e.read()
try:
 for i in range(2):
  email='capstone-avatar-'+secrets.token_hex(8)+'@example.com'; password=secrets.token_urlsafe(24)
  status,a=firebase('signUp',{'email':email,'password':password,'returnSecureToken':True})
  check(status==200,'registro temporal '+str(i+1)); a.update(email=email,password=password); accounts.append(a)
  status,_=call(base+'/functions/v1/firebase-access','POST',{},headers(a['idToken']));check(status==200,'autorizacion')
  status,r=call('https://securetoken.googleapis.com/v1/token?key='+key,'POST',{'grant_type':'refresh_token','refresh_token':a['refreshToken']},form=True)
  check(status==200,'token renovado'); a['idToken']=r['id_token']
  status,_=call(base+'/rest/v1/perfiles','POST',{'firebase_uid':a['localId'],'nombre':'Prueba avatar'},headers(a['idToken']));check(status==201,'perfil temporal')
 a,b=accounts
 # Actual JPEG fixture already in Android resources if present; encoded one-pixel image otherwise.
 import base64
 photo=base64.b64decode('/9j/4AAQSkZJRgABAQEASABIAAD/2wBDAP//////////////////////////////////////////////////////////////////////////////////////2wBDAf//////////////////////////////////////////////////////////////////////////////////////wAARCAABAAEDASIAAhEBAxEB/8QAFQABAQAAAAAAAAAAAAAAAAAAAAX/xAAUEAEAAAAAAAAAAAAAAAAAAAAA/8QAFQEBAQAAAAAAAAAAAAAAAAAAAgP/xAAUEQEAAAAAAAAAAAAAAAAAAAAA/9oADAMBAAIRAxEAPwCwAB//2Q==')
 path='/storage/v1/object/avatars/'+a['localId']+'/avatar.jpg'
 h=headers(a['idToken']);h.update({'Content-Type':'image/jpeg','x-upsert':'true'})
 status,_=raw(base+path,'POST',photo,h);check(status==200,'subir avatar propio')
 status,_=raw(base+path,'POST',photo,h);check(status==200,'reemplazar avatar propio')
 status,got=raw(base+path.replace('/object/','/object/authenticated/'),'GET',None,headers(a['idToken']));check(status==200 and got==photo,'leer avatar propio')
 status,_=raw(base+path.replace('/object/','/object/authenticated/'),'GET',None,headers(b['idToken']));check(status not in range(200,300),'B no lee avatar A')
 h=headers(b['idToken']);h.update({'Content-Type':'image/jpeg','x-upsert':'true'})
 status,_=raw(base+path,'POST',photo,h);check(status not in range(200,300),'B no reemplaza avatar A')
 status,_=raw(base+path.replace('/object/','/object/public/'),'GET',None,{});check(status not in range(200,300),'avatar no publico')
 status,info=call(base+'/functions/v1/delete-account',headers=headers(a['idToken']));check(status==200 and not info['pending'],'estado activo')
 status,_=call(base+'/functions/v1/delete-account','POST',{'uid':b['localId']},headers(a['idToken']));check(status==200,'eliminar A ignora UID B recibido')
 status,_=firebase('signInWithPassword',{'email':a['email'],'password':a['password'],'returnSecureToken':True});check(status==400,'cuenta A ya no inicia sesion')
 status,rows=call(base+'/rest/v1/perfiles?select=firebase_uid',headers=headers(a['idToken']));check(status==200 and rows==[],'token antiguo no lee perfil')
 status,_=call(base+'/rest/v1/perfiles','POST',{'firebase_uid':a['localId'],'nombre':'Recrear'},headers(a['idToken']));check(status in (401,403),'token antiguo no recrea perfil')
 h=headers(a['idToken']);h.update({'Content-Type':'image/jpeg','x-upsert':'true'})
 status,_=raw(base+path,'POST',photo,h);check(status not in range(200,300),'token antiguo no recrea avatar')
 status,rows=call(base+'/rest/v1/perfiles?select=firebase_uid',headers=headers(b['idToken']));check(status==200 and len(rows)==1,'B permanece intacta')
 print('AVATAR Y ELIMINACION REMOTOS APROBADOS',flush=True)
finally:
 for a in accounts:
  status,_=call(base+'/functions/v1/delete-account','POST',{},headers(a['idToken']))
  print('Limpieza temporal:',status,flush=True)
