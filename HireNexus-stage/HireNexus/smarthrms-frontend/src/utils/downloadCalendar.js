import {api} from '../api/axios'
export async function downloadCalendar(id){const {data}=await api.get('/recruitment/calendar/'+id,{responseType:'blob'});const url=URL.createObjectURL(data);const a=document.createElement('a');a.href=url;a.download='interview-'+id+'.ics';a.click();setTimeout(()=>URL.revokeObjectURL(url),1000)}
