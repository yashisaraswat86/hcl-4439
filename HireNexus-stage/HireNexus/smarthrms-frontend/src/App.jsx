import {Navigate,Route,Routes} from 'react-router-dom'
import {AuthProvider} from './context/AuthContext'
import ProtectedRoute from './routes/ProtectedRoute'
import DashboardLayout from './layouts/DashboardLayout'
import Auth from './pages/Auth'
import Workspace from './pages/Workspace'
export default function App(){return <AuthProvider><Routes><Route path="/" element={<Navigate to="/login" replace/>}/><Route path="/login" element={<Auth/>}/><Route path="/register" element={<Auth register/>}/><Route element={<ProtectedRoute/>}><Route path="/dashboard" element={<DashboardLayout/>}><Route index element={<Workspace/>}/><Route path=":page" element={<Workspace/>}/></Route></Route><Route path="*" element={<Navigate to="/" replace/>}/></Routes></AuthProvider>}
