import {api} from '../api/axios'
export const get=async path=>(await api.get(path)).data
export const post=(path,body)=>api.post(path,body)
export const patch=(path,body)=>api.patch(path,body)
export const statuses=['APPLIED','SHORTLISTED','INTERVIEW','SELECTED','REJECTED','WITHDRAWN','HIRED']
export const interviewStatuses=['SCHEDULED','RESCHEDULED','COMPLETED','CANCELLED']
export const offerStatuses=['OFFERED','ACCEPTED','REJECTED','EXPIRED','WITHDRAWN']
