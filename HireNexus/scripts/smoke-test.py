"""Send safe synthetic requests only to the staging loopback gateway."""
import json, urllib.request, urllib.error, uuid
BASE="http://127.0.0.1:8087"
def request(path,method="GET",body=None,token=None):
    hdr={"Accept":"application/json"}
    if body is not None: hdr["Content-Type"]="application/json"
    if token: hdr["Authorization"]="Bearer "+token
    req=urllib.request.Request(BASE+path, data=json.dumps(body).encode() if body is not None else None,method=method,headers=hdr)
    try:
        with urllib.request.urlopen(req,timeout=15) as r: return r.status,r.read(),r.headers
    except urllib.error.HTTPError as e: return e.code,e.read(),e.headers
def check(name,path,expected,method="GET",body=None,token=None):
    code,data,headers=request(path,method,body,token)
    assert code in expected, f"{name}: expected {expected}, got {code}"
    print("PASS",name)
    return data
tag=uuid.uuid4().hex[:12]
email=f"smoke-{tag}@example.test"
password="Stage_"+uuid.uuid4().hex
check("SPA login route","/login",{200})
check("public jobs","/api/jobs/published",{200})
check("private route unauthenticated","/api/users/me",{401})
check("private internal route blocked","/api/internal/notification-validity",{404})
check("Swagger inaccessible","/v3/api-docs",{404})
check("invalid token rejected","/api/users/me",{401},token="broken.jwt.token")
check("invalid login","/api/auth/login",{401},"POST",{"email":email,"password":password})
user={"name":"Synthetic Smoke Test","email":email,"password":password}
check("register candidate","/api/users/register",{201},"POST",user)
check("duplicate candidate","/api/users/register",{409},"POST",user)
login=json.loads(check("candidate login","/api/auth/login",{200},"POST",{"email":email,"password":password}))
tok=login["accessToken"]
me=json.loads(check("authenticated user","/api/users/me",{200},token=tok))
assert me["role"]=="CANDIDATE", "Public registration allowed another role"
check("RBAC: candidate forbidden from admin users","/api/admin/users",{403},token=tok)
check("candidate applications","/api/applications",{200},token=tok)
print("PASS 12 safe staging smoke checks; synthetic candidate remains in staging only")
