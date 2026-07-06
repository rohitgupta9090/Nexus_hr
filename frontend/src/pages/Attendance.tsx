import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { LogIn, LogOut as LogOutIcon } from 'lucide-react'
import { api, errorMessage } from '../lib/api'
import { useAuth, isManagerial } from '../lib/auth'
import { Badge, Button, Card, CardHeader, EmptyState, Spinner, statusColor } from '../components/ui'
import { useState } from 'react'

interface AttendanceRow {
  id: number
  workDate: string
  checkIn?: string
  checkOut?: string
  status: string
  workHours?: number
  employeeName?: string
  employeeCode?: string
}

export default function Attendance() {
  const { user } = useAuth()
  const queryClient = useQueryClient()
  const [error, setError] = useState('')

  const { data: today } = useQuery({
    queryKey: ['attendance', 'today'],
    queryFn: async () => (await api.get('/api/attendance/today')).data,
  })

  const { data: history, isLoading } = useQuery({
    queryKey: ['attendance', 'me'],
    queryFn: async () => (await api.get<AttendanceRow[]>('/api/attendance/me')).data,
  })

  const { data: team } = useQuery({
    queryKey: ['attendance', 'team'],
    queryFn: async () => (await api.get<AttendanceRow[]>('/api/attendance/team')).data,
    enabled: user?.role === 'MANAGER',
  })

  const { data: all } = useQuery({
    queryKey: ['attendance', 'all'],
    queryFn: async () => (await api.get<AttendanceRow[]>('/api/attendance/all')).data,
    enabled: user?.role === 'ADMIN' || user?.role === 'HR',
  })

  function act(path: string, params?: Record<string, unknown>) {
    setError('')
    return api
      .post(path, null, { params })
      .then(() => queryClient.invalidateQueries({ queryKey: ['attendance'] }))
      .catch((e) => setError(errorMessage(e)))
  }

  const checkIn = useMutation({ mutationFn: () => act('/api/attendance/check-in') })
  const checkInWfh = useMutation({ mutationFn: () => act('/api/attendance/check-in', { wfh: true }) })
  const checkOut = useMutation({ mutationFn: () => act('/api/attendance/check-out') })

  const teamRows = user?.role === 'MANAGER' ? team : all

  return (
    <div className="space-y-4">
      <h1 className="text-xl font-bold">Attendance</h1>

      <Card className="p-5">
        <div className="flex flex-wrap items-center justify-between gap-4">
          <div>
            <p className="text-sm font-semibold">Today · {new Date().toLocaleDateString('en-IN', { weekday: 'long', day: 'numeric', month: 'long' })}</p>
            {today?.checkedIn ? (
              <p className="mt-1 text-sm text-slate-500">
                Checked in at <span className="font-medium text-slate-900 dark:text-slate-100">{today.checkIn}</span>
                {today.checkOut && (
                  <> · out at <span className="font-medium text-slate-900 dark:text-slate-100">{today.checkOut}</span> · {today.workHours}h</>
                )}{' '}
                <Badge color={statusColor(today.status)}>{today.status}</Badge>
              </p>
            ) : (
              <p className="mt-1 text-sm text-slate-500">You haven't checked in yet.</p>
            )}
          </div>
          <div className="flex gap-2">
            {!today?.checkedIn && (
              <>
                <Button onClick={() => checkIn.mutate()}><LogIn size={16} /> Check in</Button>
                <Button variant="secondary" onClick={() => checkInWfh.mutate()}>WFH check-in</Button>
              </>
            )}
            {today?.checkedIn && !today?.checkOut && (
              <Button variant="secondary" onClick={() => checkOut.mutate()}><LogOutIcon size={16} /> Check out</Button>
            )}
          </div>
        </div>
        {error && <p className="mt-3 rounded-lg bg-rose-50 px-3 py-2 text-xs text-rose-700 dark:bg-rose-500/10 dark:text-rose-400">{error}</p>}
      </Card>

      <div className={`grid gap-4 ${isManagerial(user?.role) ? 'lg:grid-cols-2' : ''}`}>
        <Card>
          <CardHeader title="My history" subtitle="Last 30 days" />
          {isLoading ? (
            <Spinner />
          ) : history?.length ? (
            <div className="max-h-96 overflow-y-auto">
              <table className="w-full text-sm">
                <tbody className="divide-y divide-slate-50 dark:divide-slate-800/50">
                  {history.map((a) => (
                    <tr key={a.id}>
                      <td className="px-5 py-2.5 text-slate-500">{a.workDate}</td>
                      <td className="px-5 py-2.5">{a.checkIn ?? '—'} → {a.checkOut ?? '—'}</td>
                      <td className="px-5 py-2.5">{a.workHours != null ? `${a.workHours}h` : ''}</td>
                      <td className="px-5 py-2.5 text-right"><Badge color={statusColor(a.status)}>{a.status}</Badge></td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          ) : (
            <EmptyState message="No attendance yet" />
          )}
        </Card>

        {isManagerial(user?.role) && (
          <Card>
            <CardHeader title={user?.role === 'MANAGER' ? "Team today" : 'Organisation today'} subtitle="Who is in" />
            {teamRows?.length ? (
              <div className="max-h-96 overflow-y-auto">
                <table className="w-full text-sm">
                  <tbody className="divide-y divide-slate-50 dark:divide-slate-800/50">
                    {teamRows.map((a) => (
                      <tr key={a.id}>
                        <td className="px-5 py-2.5">
                          <p className="font-medium">{a.employeeName}</p>
                          <p className="text-xs text-slate-500">{a.employeeCode}</p>
                        </td>
                        <td className="px-5 py-2.5 text-slate-500">{a.checkIn ?? '—'}</td>
                        <td className="px-5 py-2.5 text-right"><Badge color={statusColor(a.status)}>{a.status}</Badge></td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            ) : (
              <EmptyState message="No check-ins yet today" />
            )}
          </Card>
        )}
      </div>
    </div>
  )
}
