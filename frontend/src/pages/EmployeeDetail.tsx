import { useParams } from 'react-router-dom'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { BrainCircuit } from 'lucide-react'
import { api } from '../lib/api'
import { useAuth, isHr, isManagerial } from '../lib/auth'
import { Badge, Button, Card, CardHeader, Spinner, statusColor } from '../components/ui'

interface Factor {
  name: string
  weight: number
  score: number
  detail: string
}

export default function EmployeeDetail() {
  const { id } = useParams()
  const { user } = useAuth()
  const queryClient = useQueryClient()

  const { data: emp, isLoading } = useQuery({
    queryKey: ['employee', id],
    queryFn: async () => (await api.get(`/api/employees/${id}`)).data,
  })

  const { data: insight } = useQuery({
    queryKey: ['insight', id],
    queryFn: async () => (await api.get(`/api/ai/insights/employee/${id}`)).data,
    enabled: isManagerial(user?.role),
  })

  const { data: attendance } = useQuery({
    queryKey: ['attendance', 'employee', id],
    queryFn: async () => (await api.get(`/api/attendance/employee/${id}`, { params: { days: 14 } })).data,
    enabled: isManagerial(user?.role),
  })

  const offboard = useMutation({
    mutationFn: () => api.post(`/api/employees/${id}/offboard`),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['employee', id] }),
  })
  const activate = useMutation({
    mutationFn: () => api.post(`/api/employees/${id}/activate`),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['employee', id] }),
  })

  if (isLoading || !emp) return <Spinner />

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <h1 className="text-xl font-bold">{emp.firstName} {emp.lastName}</h1>
          <p className="text-sm text-slate-500">
            {emp.employeeCode} · {emp.designation} · {emp.departmentName}
          </p>
        </div>
        <div className="flex items-center gap-2">
          <Badge color={statusColor(emp.status)}>{emp.status}</Badge>
          {isHr(user?.role) && emp.status === 'ONBOARDING' && (
            <Button size="sm" onClick={() => activate.mutate()}>Activate</Button>
          )}
          {isHr(user?.role) && emp.status !== 'OFFBOARDED' && (
            <Button size="sm" variant="danger" onClick={() => { if (confirm(`Offboard ${emp.firstName}?`)) offboard.mutate() }}>
              Offboard
            </Button>
          )}
        </div>
      </div>

      <div className="grid gap-4 lg:grid-cols-2">
        <Card>
          <CardHeader title="Profile" />
          <dl className="grid grid-cols-2 gap-x-4 gap-y-3 p-5 text-sm">
            <div><dt className="text-xs text-slate-500">Email</dt><dd className="mt-0.5">{emp.email}</dd></div>
            <div><dt className="text-xs text-slate-500">Phone</dt><dd className="mt-0.5">{emp.phone ?? '—'}</dd></div>
            <div><dt className="text-xs text-slate-500">Role</dt><dd className="mt-0.5">{emp.role}</dd></div>
            <div><dt className="text-xs text-slate-500">Manager</dt><dd className="mt-0.5">{emp.managerName ?? '—'}</dd></div>
            <div><dt className="text-xs text-slate-500">Joined</dt><dd className="mt-0.5">{emp.joiningDate}</dd></div>
            <div><dt className="text-xs text-slate-500">Skills</dt><dd className="mt-0.5">{emp.skills || '—'}</dd></div>
          </dl>
        </Card>

        {insight && (
          <Card>
            <CardHeader
              title="AI insight"
              subtitle="Attrition risk and engagement"
              action={<BrainCircuit size={18} className="text-indigo-500" />}
            />
            <div className="space-y-4 p-5">
              <div className="flex items-center gap-6">
                <div>
                  <p className="text-xs text-slate-500">Attrition risk</p>
                  <p className="text-2xl font-bold">{insight.attritionRisk}%</p>
                  <Badge color={statusColor(insight.riskLevel)}>{insight.riskLevel}</Badge>
                </div>
                <div>
                  <p className="text-xs text-slate-500">Engagement</p>
                  <p className="text-2xl font-bold">{insight.engagementScore}<span className="text-sm text-slate-400">/100</span></p>
                </div>
              </div>
              <div className="space-y-2">
                {insight.factors.map((f: Factor) => (
                  <div key={f.name}>
                    <div className="flex justify-between text-xs">
                      <span className="font-medium">{f.name}</span>
                      <span className="text-slate-500">{Math.round(f.score)}/100</span>
                    </div>
                    <div className="mt-1 h-1.5 rounded-full bg-slate-100 dark:bg-slate-800">
                      <div
                        className={`h-1.5 rounded-full ${f.score >= 65 ? 'bg-emerald-500' : f.score >= 45 ? 'bg-amber-500' : 'bg-rose-500'}`}
                        style={{ width: `${f.score}%` }}
                      />
                    </div>
                    <p className="mt-0.5 text-[11px] text-slate-500">{f.detail}</p>
                  </div>
                ))}
              </div>
              <div className="rounded-lg bg-indigo-50 p-3 text-xs text-indigo-900 dark:bg-indigo-500/10 dark:text-indigo-200">
                <span className="font-semibold">Recommendation: </span>{insight.recommendation}
              </div>
              {insight.skillGaps?.length > 0 && (
                <div className="flex flex-wrap items-center gap-1.5">
                  <span className="text-xs font-medium text-slate-500">Skill gaps:</span>
                  {insight.skillGaps.map((s: string) => <Badge key={s} color="yellow">{s}</Badge>)}
                </div>
              )}
            </div>
          </Card>
        )}
      </div>

      {attendance && (
        <Card>
          <CardHeader title="Recent attendance" subtitle="Last 14 days" />
          <div className="flex flex-wrap gap-2 p-5">
            {attendance.length === 0 && <p className="text-sm text-slate-500">No attendance records</p>}
            {attendance.map((a: { id: number; workDate: string; status: string; workHours?: number }) => (
              <div key={a.id} className="rounded-lg border border-slate-200 px-3 py-2 text-center dark:border-slate-700">
                <p className="text-[11px] text-slate-500">{a.workDate.slice(5)}</p>
                <Badge color={statusColor(a.status)}>{a.status}</Badge>
                {a.workHours != null && <p className="mt-1 text-[11px] text-slate-500">{a.workHours}h</p>}
              </div>
            ))}
          </div>
        </Card>
      )}
    </div>
  )
}
