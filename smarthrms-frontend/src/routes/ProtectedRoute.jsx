import {Navigate,Outlet} from 'react-router-dom'
import {useAuth} from '../context/auth'
export default function ProtectedRoute(){const {user,loading}=useAuth();return loading?<p className="p-8">Loading workspace…</p>:user?<Outlet/>:<Navigate to="/login" replace/>}
