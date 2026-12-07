import axios from 'axios'
export const api = axios.create({baseURL: import.meta.env.VITE_API_BASE_URL || 'http://localhost:9090/api'})
api.interceptors.request.use(config => { const token=sessionStorage.getItem('hrmsToken'); if(token) config.headers.Authorization=`Bearer ${token}`; return config })
export const errorText=e=>e.response?.data?.message || e.response?.data?.error || e.message || 'Request failed'
export async function download(path){const {data}=await api.get(path,{responseType:'blob'});const url=URL.createObjectURL(data);const a=document.createElement('a');a.href=url;a.download='resume.pdf';a.click();setTimeout(()=>URL.revokeObjectURL(url),1000)}
