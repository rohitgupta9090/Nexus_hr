import { useState, type FormEvent } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Plus, Star } from 'lucide-react'
import { api, errorMessage } from '../lib/api'
import { useAuth, isManagerial } from '../lib/auth'
import { Badge, Button, Card, CardHeader, EmptyState, Input, Label, Modal, Select, Spinner, statusColor, Textarea } from '../components/ui'

interface GoalRow {
  id: number
  title: string
  description?: string
  dueDate?: string
  progress: number
  status: string
}

interface ReviewRow {
  id: number
  cycle: string
  employeeName: string
  reviewerName: string
  ratingTechnical: number
  ratingCommunication: number
  ratingTeamwork: number
  ratingOwnership: number
  overallRating: number
  strengths?: string
  improvements?: string
  status: string
}

interface TeamMember {
  id: number
  firstName: string
  lastName: string
}

function GoalModal({ onClose }: { onClose: () => void }) {
  const queryClient = useQueryClient()
  const [form, setForm] = useState({ title: '', description: '', dueDate: '' })
  const [error, setError] = useState('')

  const mutation = useMutation({
    mutationFn: () => api.post('/api/performance/goals', { ...form, dueDate: form.dueDate || null }),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['performance'] })
      onClose()
    },
    onError: (e) => setError(errorMessage(e)),
  })

  function submit(e: FormEvent) {
    e.preventDefault()
    mutation.mutate()
  }

  return (
    <Modal title="New goal" onClose={onClose}>
      <form onSubmit={submit} className="space-y-3">
        <div>
          <Label>Title</Label>
          <Input required value={form.title} onChange={(e) => setForm({ ...form, title: e.target.value })} />
        </div>
        <div>
          <Label>Description</Label>
          <Textarea rows={3} value={form.description} onChange={(e) => setForm({ ...form, description: e.target.value })} />
        </div>
        <div>
          <Label>Due date</Label>
          <Input type="date" value={form.dueDate} onChange={(e) => setForm({ ...form, dueDate: e.target.value })} />
        </div>
        {error && <p className="text-xs text-rose-600">{error}</p>}
        <Button type="submit" className="w-full" disabled={mutation.isPending}>Create goal</Button>
      </form>
    </Modal>
  )
}

function RatingInput({ label, value, onChange }: { label: string; value: number; onChange: (v: number) => void }) {
  return (
    <div className="flex items-center justify-between">
      <span className="text-xs font-medium text-slate-600 dark:text-slate-300">{label}</span>
      <div className="flex gap-0.5">
        {[1, 2, 3, 4, 5].map((n) => (
          <button key={n} type="button" onClick={() => onChange(n)} aria-label={`${label} ${n}`}>
            <Star size={18} className={n <= value ? 'fill-amber-400 text-amber-400' : 'text-slate-300 dark:text-slate-600'} />
          </button>
        ))}
      </div>
    </div>
  )
}

function ReviewModal({ team, onClose }: { team: TeamMember[]; onClose: () => void }) {
  const queryClient = useQueryClient()
  const [error, setError] = useState('')
  const [form, setForm] = useState({
    employeeId: team[0]?.id ?? 0,
    cycle: `${new Date().getFullYear()}-H${new Date().getMonth() < 6 ? 1 : 2}`,
    ratingTechnical: 3, ratingCommunication: 3, ratingTeamwork: 3, ratingOwnership: 3,
    strengths: '', improvements: '',
  })

  const mutation = useMutation({
    mutationFn: () => api.post('/api/performance/reviews', form),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['performance'] })
      onClose()
    },
    onError: (e) => setError(errorMessage(e)),
  })

  return (
    <Modal title="Submit performance review" onClose={onClose}>
      <form onSubmit={(e) => { e.preventDefault(); mutation.mutate() }} className="space-y-3">
        <div className="grid grid-cols-2 gap-3">
          <div>
            <Label>Employee</Label>
            <Select value={form.employeeId} onChange={(e) => setForm({ ...form, employeeId: Number(e.target.value) })}>
              {team.map((t) => (
                <option key={t.id} value={t.id}>{t.firstName} {t.lastName}</option>
              ))}
            </Select>
          </div>
          <div>
            <Label>Cycle</Label>
            <Input value={form.cycle} onChange={(e) => setForm({ ...form, cycle: e.target.value })} />
          </div>
        </div>
        <div className="space-y-2 rounded-lg border border-slate-200 p-3 dark:border-slate-700">
          <RatingInput label="Technical" value={form.ratingTechnical} onChange={(v) => setForm({ ...form, ratingTechnical: v })} />
          <RatingInput label="Communication" value={form.ratingCommunication} onChange={(v) => setForm({ ...form, ratingCommunication: v })} />
          <RatingInput label="Teamwork" value={form.ratingTeamwork} onChange={(v) => setForm({ ...form, ratingTeamwork: v })} />
          <RatingInput label="Ownership" value={form.ratingOwnership} onChange={(v) => setForm({ ...form, ratingOwnership: v })} />
        </div>
        <div>
          <Label>Strengths</Label>
          <Textarea rows={2} value={form.strengths} onChange={(e) => setForm({ ...form, strengths: e.target.value })} />
        </div>
        <div>
          <Label>Areas to improve</Label>
          <Textarea rows={2} value={form.improvements} onChange={(e) => setForm({ ...form, improvements: e.target.value })} />
        </div>
        {error && <p className="text-xs text-rose-600">{error}</p>}
        <Button type="submit" className="w-full" disabled={mutation.isPending}>Submit review</Button>
      </form>
    </Modal>
  )
}

export default function Performance() {
  const { user } = useAuth()
  const queryClient = useQueryClient()
  const [showGoal, setShowGoal] = useState(false)
  const [showReview, setShowReview] = useState(false)

  const { data: goals, isLoading } = useQuery({
    queryKey: ['performance', 'goals'],
    queryFn: async () => (await api.get<GoalRow[]>('/api/performance/goals/me')).data,
  })

  const { data: reviews } = useQuery({
    queryKey: ['performance', 'reviews'],
    queryFn: async () => (await api.get<ReviewRow[]>('/api/performance/reviews/me')).data,
  })

  const { data: team } = useQuery({
    queryKey: ['employees', 'team'],
    queryFn: async () => (await api.get<TeamMember[]>('/api/employees/team')).data,
    enabled: isManagerial(user?.role),
  })

  const updateProgress = useMutation({
    mutationFn: ({ id, progress }: { id: number; progress: number }) =>
      api.patch(`/api/performance/goals/${id}`, { progress }),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['performance'] }),
  })

  const acknowledge = useMutation({
    mutationFn: (id: number) => api.post(`/api/performance/reviews/${id}/acknowledge`),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['performance'] }),
  })

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h1 className="text-xl font-bold">Performance</h1>
        <div className="flex gap-2">
          {isManagerial(user?.role) && !!team?.length && (
            <Button variant="secondary" onClick={() => setShowReview(true)}>
              <Star size={15} /> Review team member
            </Button>
          )}
          <Button onClick={() => setShowGoal(true)}>
            <Plus size={16} /> New goal
          </Button>
        </div>
      </div>

      <Card>
        <CardHeader title="My goals" subtitle="Drag the slider to update progress" />
        {isLoading ? (
          <Spinner />
        ) : goals?.length ? (
          <div className="divide-y divide-slate-50 dark:divide-slate-800/50">
            {goals.map((g) => (
              <div key={g.id} className="px-5 py-4">
                <div className="flex items-center justify-between">
                  <div>
                    <p className="text-sm font-medium">{g.title}</p>
                    <p className="text-xs text-slate-500">{g.description}{g.dueDate && ` · due ${g.dueDate}`}</p>
                  </div>
                  <Badge color={statusColor(g.status)}>{g.status}</Badge>
                </div>
                <div className="mt-3 flex items-center gap-3">
                  <input
                    type="range"
                    min={0}
                    max={100}
                    step={5}
                    defaultValue={g.progress}
                    className="h-1.5 flex-1 accent-indigo-600"
                    onMouseUp={(e) => updateProgress.mutate({ id: g.id, progress: Number((e.target as HTMLInputElement).value) })}
                    onTouchEnd={(e) => updateProgress.mutate({ id: g.id, progress: Number((e.target as HTMLInputElement).value) })}
                  />
                  <span className="w-10 text-right text-xs font-semibold">{g.progress}%</span>
                </div>
              </div>
            ))}
          </div>
        ) : (
          <EmptyState message="No goals yet — create one!" />
        )}
      </Card>

      <Card>
        <CardHeader title="My reviews" />
        {reviews?.length ? (
          <div className="divide-y divide-slate-50 dark:divide-slate-800/50">
            {reviews.map((r) => (
              <div key={r.id} className="px-5 py-4">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div>
                    <p className="text-sm font-medium">
                      {r.cycle} · <span className="text-amber-500">★ {r.overallRating}</span>
                    </p>
                    <p className="text-xs text-slate-500">by {r.reviewerName}</p>
                  </div>
                  <div className="flex items-center gap-2">
                    <Badge color={statusColor(r.status)}>{r.status}</Badge>
                    {r.status !== 'ACKNOWLEDGED' && (
                      <Button size="sm" variant="secondary" onClick={() => acknowledge.mutate(r.id)}>Acknowledge</Button>
                    )}
                  </div>
                </div>
                <div className="mt-2 grid grid-cols-2 gap-x-6 gap-y-1 text-xs text-slate-500 sm:grid-cols-4">
                  <span>Technical: {r.ratingTechnical}/5</span>
                  <span>Communication: {r.ratingCommunication}/5</span>
                  <span>Teamwork: {r.ratingTeamwork}/5</span>
                  <span>Ownership: {r.ratingOwnership}/5</span>
                </div>
                {r.strengths && <p className="mt-2 text-xs"><span className="font-medium text-emerald-600">Strengths:</span> {r.strengths}</p>}
                {r.improvements && <p className="mt-1 text-xs"><span className="font-medium text-amber-600">Improve:</span> {r.improvements}</p>}
              </div>
            ))}
          </div>
        ) : (
          <EmptyState message="No reviews yet" />
        )}
      </Card>

      {showGoal && <GoalModal onClose={() => setShowGoal(false)} />}
      {showReview && team && <ReviewModal team={team} onClose={() => setShowReview(false)} />}
    </div>
  )
}
