import {useEffect,useState} from 'react'
import {api} from '../api/axios'
import {Auth} from './auth'
export function AuthProvider({children}){const [user,setUser]=useState(null),[loading,setLoading]=useState(()=>Boolean(sessionStorage.getItem('hrmsToken')));function logout(){sessionStorage.removeItem('hrmsToken');setUser(null)}
useEffect(()=>{if(!sessionStorage.getItem('hrmsToken'))return;api.get('/users/me').then(r=>setUser(r.data)).catch(logout).finally(()=>setLoading(false))},[])
async function login(body){const {data}=await api.post('/auth/login',body);sessionStorage.setItem('hrmsToken',data.accessToken);try{const r=await api.get('/users/me');setUser(r.data);return r.data}catch(e){logout();throw e}}
return <Auth.Provider value={{user,loading,login,logout}}>{children}</Auth.Provider>}
