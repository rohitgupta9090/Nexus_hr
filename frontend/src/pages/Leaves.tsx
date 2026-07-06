import { useState, type FormEvent } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Plus } from 'lucide-react'
import { api, errorMessage } from '../lib/api'
import { useAuth, isManagerial } from '../lib/auth'
import { Badge, Button, Card, CardHeader, EmptyState, Input, Label, Modal, Select, Spinner, statusColor, Textarea } from '../components/ui'

interface LeaveRow {
  id: number
  type: string
  startDate: string
  endDate: string
  days: number
  reason?: string
  status: string
  decisionNote?: string
  approverName?: string
  employeeName?: string
  employeeCode?: string
}

interface Balance {
  type: string
  allocated: number
  used: number
  remaining: number
}

function ApplyModal({ onClose }: { onClose: () => void }) {
  const queryClient = useQueryClient()
  const [error, setError] = useState('')
  const [form, setForm] = useState({
    type: 'ANNUAL',
    startDate: new Date().toISOString().slice(0, 10),
    endDate: new Date().toISOString().slice(0, 10),
    reason: '',
  })

  const mutation = useMutation({
    mutationFn: () => api.post('/api/leaves', form),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['leaves'] })
      onClose()
    },
    onError: (err) => setError(errorMessage(err)),
  })

  function submit(e: FormEvent) {
    e.preventDefault()
    setError('')
    mutation.mutate()
  }

  return (
    <Modal title="Apply for leave" onClose={onClose}>
      <form onSubmit={submit} className="space-y-3">
        <div>
          <Label>Type</Label>
          <Select value={form.type} onChange={(e) => setForm({ ...form, type: e.target.value })}>
            {['ANNUAL', 'SICK', 'CASUAL', 'MATERNITY', 'PATERNITY', 'UNPAID'].map((t) => (
              <option key={t} value={t}>{t.charAt(0) + t.slice(1).toLowerCase()}</option>
            ))}
          </Select>
        </div>
        <div className="grid grid-cols-2 gap-3">
          <div>
            <Label>From</Label>
            <Input type="date" required value={form.startDate} onChange={(e) => setForm({ ...form, startDate: e.target.value })} />
          </div>
          <div>
            <Label>To</Label>
            <Input type="date" required value={form.endDate} onChange={(e) => setForm({ ...form, endDate: e.target.value })} />
          </div>
        </div>
        <div>
          <Label>Reason</Label>
          <Textarea rows={3} value={form.reason} onChange={(e) => setForm({ ...form, reason: e.target.value })} />
        </div>
        {error && <p className="rounded-lg bg-rose-50 px-3 py-2 text-xs text-rose-700 dark:bg-rose-500/10 dark:text-rose-400">{error}</p>}
        <Button type="submit" disabled={mutation.isPending} className="w-full">
          {mutation.isPending ? 'Submitting…' : 'Submit request'}
        </Button>
      </form>
    </Modal>
  )
}

export default function Leaves() {
  const { user } = useAuth()
  const queryClient = useQueryClient()
  const [showApply, setShowApply] = useState(false)

  const { data: balances } = useQuery({
    queryKey: ['leaves', 'balances'],
    queryFn: async () => (await api.get<Balance[]>('/api/leaves/balances')).data,
  })

  const { data: mine, isLoading } = useQuery({
    queryKey: ['leaves', 'me'],
    queryFn: async () => (await api.get<LeaveRow[]>('/api/leaves/me')).data,
  })

  const { data: pending } = useQuery({
    queryKey: ['leaves', 'pending'],
    queryFn: async () => (await api.get<LeaveRow[]>('/api/leaves/pending')).data,
    enabled: isManagerial(user?.role),
  })

  const decide = useMutation({
    mutationFn: ({ id, action }: { id: number; action: 'approve' | 'reject' }) =>
      api.post(`/api/leaves/${id}/${action}`, {}),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['leaves'] }),
  })

  const cancel = useMutation({
    mutationFn: (id: number) => api.post(`/api/leaves/${id}/cancel`),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['leaves'] }),
  })

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h1 className="text-xl font-bold">Leaves</h1>
        <Button onClick={() => setShowApply(true)}>
          <Plus size={16} /> Apply for leave
        </Button>
      </div>

      <div className="grid grid-cols-3 gap-4">
        {balances?.map((b) => (
          <Card key={b.type} className="p-4 text-center">
            <p className="text-xs font-medium uppercase tracking-wide text-slate-500">{b.type}</p>
            <p className="mt-1 text-2xl font-bold">{b.remaining}</p>
            <p className="text-xs text-slate-500">of {b.allocated} left</p>
          </Card>
        ))}
      </div>

      {isManagerial(user?.role) && (
        <Card>
          <CardHeader title="Pending approvals" subtitle={user?.role === 'MANAGER' ? 'Requests from your team' : 'All pending requests'} />
          {pending?.length ? (
            <div className="divide-y divide-slate-50 dark:divide-slate-800/50">
              {pending.map((l) => (
                <div key={l.id} className="flex flex-wrap items-center justify-between gap-3 px-5 py-3">
                  <div>
                    <p className="text-sm font-medium">
                      {l.employeeName} <span className="text-xs text-slate-500">({l.employeeCode})</span>
                    </p>
                    <p className="text-xs text-slate-500">
                      {l.type} · {l.startDate} → {l.endDate} · {l.days} day(s){l.reason && ` · ${l.reason}`}
                    </p>
                  </div>
                  <div className="flex gap-2">
                    <Button size="sm" onClick={() => decide.mutate({ id: l.id, action: 'approve' })}>Approve</Button>
                    <Button size="sm" variant="danger" onClick={() => decide.mutate({ id: l.id, action: 'reject' })}>Reject</Button>
                  </div>
                </div>
              ))}
            </div>
          ) : (
            <EmptyState message="Nothing waiting for you 🎉" />
          )}
        </Card>
      )}

      <Card>
        <CardHeader title="My requests" />
        {isLoading ? (
          <Spinner />
        ) : mine?.length ? (
          <div className="divide-y divide-slate-50 dark:divide-slate-800/50">
            {mine.map((l) => (
              <div key={l.id} className="flex flex-wrap items-center justify-between gap-3 px-5 py-3">
                <div>
                  <p className="text-sm font-medium">
                    {l.type} · {l.startDate} → {l.endDate} <span className="text-slate-500">({l.days} day{l.days > 1 ? 's' : ''})</span>
                  </p>
                  <p className="text-xs text-slate-500">
                    {l.reason}
                    {l.approverName && ` · decided by ${l.approverName}`}
                    {l.decisionNote && ` · "${l.decisionNote}"`}
                  </p>
                </div>
                <div className="flex items-center gap-2">
                  <Badge color={statusColor(l.status)}>{l.status}</Badge>
                  {l.status === 'PENDING' && (
                    <Button size="sm" variant="ghost" onClick={() => cancel.mutate(l.id)}>Cancel</Button>
                  )}
                </div>
              </div>
            ))}
          </div>
        ) : (
          <EmptyState message="No leave requests yet" />
        )}
      </Card>

      {showApply && <ApplyModal onClose={() => setShowApply(false)} />}
    </div>
  )
}
