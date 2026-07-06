import { useQuery } from '@tanstack/react-query'
import { Link } from 'react-router-dom'
import { BarChart, Bar, XAxis, YAxis, Tooltip, ResponsiveContainer, PieChart, Pie, Cell, Legend } from 'recharts'
import { CalendarCheck, Clock, Palmtree, Target, Users, Wallet } from 'lucide-react'
import { api } from '../lib/api'
import { useAuth, isHr, isManagerial } from '../lib/auth'
import { Card, CardHeader, Spinner, StatCard, Badge, Button } from '../components/ui'

const PIE_COLORS = ['#6366f1', '#22c55e', '#f59e0b', '#ec4899', '#06b6d4', '#8b5cf6']

function AdminDashboard() {
  const { data, isLoading } = useQuery({
    queryKey: ['dashboard', 'admin'],
    queryFn: async () => (await api.get('/api/dashboard/admin')).data,
  })
  if (isLoading || !data) return <Spinner />

  const att = data.attendanceToday
  return (
    <div className="space-y-4">
      <div className="grid grid-cols-2 gap-4 lg:grid-cols-4">
        <StatCard label="Headcount" value={data.headcount} sub={`${data.onboarding} onboarding`} icon={<Users size={18} />} />
        <StatCard label="Checked in today" value={`${att.checkedIn}/${att.expected}`} sub={`${att.wfh} WFH · ${att.late} late`} icon={<CalendarCheck size={18} />} />
        <StatCard label="Pending leaves" value={data.pendingLeaves} sub="awaiting decision" icon={<Palmtree size={18} />} />
        <StatCard
          label="Last payroll (net)"
          value={data.payrollTrend?.[0] ? `₹${(data.payrollTrend[0].totalNet / 100000).toFixed(1)}L` : '—'}
          sub={data.payrollTrend?.[0]?.label}
          icon={<Wallet size={18} />}
        />
      </div>
      <div className="grid gap-4 lg:grid-cols-2">
        <Card>
          <CardHeader title="Payroll cost trend" subtitle="Net payout per month" />
          <div className="h-64 p-4">
            <ResponsiveContainer>
              <BarChart data={[...(data.payrollTrend ?? [])].reverse()}>
                <XAxis dataKey="label" fontSize={12} tickLine={false} axisLine={false} />
                <YAxis fontSize={12} tickLine={false} axisLine={false} tickFormatter={(v: number) => `₹${(v / 100000).toFixed(1)}L`} />
                <Tooltip formatter={(v) => [`₹${Number(v).toLocaleString('en-IN')}`, 'Net payout']} />
                <Bar dataKey="totalNet" fill="#6366f1" radius={[6, 6, 0, 0]} />
              </BarChart>
            </ResponsiveContainer>
          </div>
        </Card>
        <Card>
          <CardHeader title="Department distribution" subtitle="Active employees per department" />
          <div className="h-64 p-4">
            <ResponsiveContainer>
              <PieChart>
                <Pie data={data.departments} dataKey="count" nameKey="name" innerRadius={50} outerRadius={80} paddingAngle={3}>
                  {data.departments?.map((_: unknown, i: number) => (
                    <Cell key={i} fill={PIE_COLORS[i % PIE_COLORS.length]} />
                  ))}
                </Pie>
                <Tooltip />
                <Legend />
              </PieChart>
            </ResponsiveContainer>
          </div>
        </Card>
      </div>
    </div>
  )
}

function ManagerDashboard() {
  const { data, isLoading } = useQuery({
    queryKey: ['dashboard', 'manager'],
    queryFn: async () => (await api.get('/api/dashboard/manager')).data,
  })
  if (isLoading || !data) return <Spinner />

  return (
    <div className="space-y-4">
      <div className="grid grid-cols-2 gap-4 lg:grid-cols-3">
        <StatCard label="Team size" value={data.teamSize} icon={<Users size={18} />} />
        <StatCard label="Present today" value={`${data.teamAttendanceToday}/${data.teamSize}`} icon={<CalendarCheck size={18} />} />
        <StatCard label="Pending approvals" value={data.pendingApprovals} icon={<Clock size={18} />} />
      </div>
      <Card>
        <CardHeader
          title="My team"
          subtitle="30-day attendance rate"
          action={<Link to="/leaves"><Button size="sm" variant="secondary">Review leaves</Button></Link>}
        />
        <div className="divide-y divide-slate-100 dark:divide-slate-800">
          {data.team?.map((t: { id: number; name: string; designation: string; attendanceRate: number }) => (
            <Link key={t.id} to={`/employees/${t.id}`} className="flex items-center justify-between px-5 py-3 hover:bg-slate-50 dark:hover:bg-slate-800/50">
              <div>
                <p className="text-sm font-medium">{t.name}</p>
                <p className="text-xs text-slate-500">{t.designation}</p>
              </div>
              <Badge color={t.attendanceRate >= 85 ? 'green' : t.attendanceRate >= 70 ? 'yellow' : 'red'}>
                {t.attendanceRate}%
              </Badge>
            </Link>
          ))}
        </div>
      </Card>
    </div>
  )
}

function EmployeeHome() {
  const { data, isLoading } = useQuery({
    queryKey: ['dashboard', 'me'],
    queryFn: async () => (await api.get('/api/dashboard/me')).data,
  })
  const { data: balances } = useQuery({
    queryKey: ['leaves', 'balances'],
    queryFn: async () => (await api.get('/api/leaves/balances')).data,
  })
  if (isLoading || !data) return <Spinner />

  const totalRemaining = balances?.reduce((s: number, b: { remaining: number }) => s + b.remaining, 0)
  return (
    <div className="grid grid-cols-2 gap-4 lg:grid-cols-3">
      <StatCard label="My attendance (30d)" value={`${data.attendanceRate}%`} icon={<CalendarCheck size={18} />} />
      <StatCard label="Leave days left" value={totalRemaining ?? '—'} sub="across all types" icon={<Palmtree size={18} />} />
      <StatCard label="Goal progress" value={`${data.avgGoalProgress}%`} sub={`${data.goalCount} active goals`} icon={<Target size={18} />} />
    </div>
  )
}

export default function Dashboard() {
  const { user } = useAuth()
  const greeting = new Date().getHours() < 12 ? 'Good morning' : new Date().getHours() < 17 ? 'Good afternoon' : 'Good evening'

  return (
    <div className="space-y-5">
      <div>
        <h1 className="text-xl font-bold">
          {greeting}, {user?.fullName.split(' ')[0]} 👋
        </h1>
        <p className="text-sm text-slate-500 dark:text-slate-400">Here's what's happening in your workspace today.</p>
      </div>
      {isHr(user?.role) ? <AdminDashboard /> : isManagerial(user?.role) ? <ManagerDashboard /> : <EmployeeHome />}
      {user?.role === 'MANAGER' && <EmployeeHome />}
    </div>
  )
}
