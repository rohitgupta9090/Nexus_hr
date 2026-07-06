import { useState, type FormEvent } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Link } from 'react-router-dom'
import { Search, UserPlus } from 'lucide-react'
import { api, errorMessage } from '../lib/api'
import { useAuth, isHr } from '../lib/auth'
import { Badge, Button, Card, EmptyState, Input, Label, Modal, Select, Spinner, statusColor } from '../components/ui'

interface EmployeeRow {
  id: number
  employeeCode: string
  firstName: string
  lastName: string
  email: string
  role: string
  status: string
  departmentName: string
  designation: string
}

interface Department {
  id: number
  name: string
}

function OnboardModal({ departments, onClose }: { departments: Department[]; onClose: () => void }) {
  const queryClient = useQueryClient()
  const [error, setError] = useState('')
  const [tempPassword, setTempPassword] = useState('')
  const [form, setForm] = useState({
    firstName: '', lastName: '', email: '', phone: '', role: 'EMPLOYEE',
    departmentId: departments[0]?.id ?? 1, managerId: '', designation: '',
    joiningDate: new Date().toISOString().slice(0, 10), skills: '', basicSalary: '50000',
  })

  const { data: managers } = useQuery({
    queryKey: ['employees', 'managers'],
    queryFn: async () =>
      (await api.get('/api/employees', { params: { size: 100 } })).data.content as EmployeeRow[],
  })

  const mutation = useMutation({
    mutationFn: async () =>
      (
        await api.post('/api/employees', {
          ...form,
          managerId: form.managerId ? Number(form.managerId) : null,
          departmentId: Number(form.departmentId),
          basicSalary: Number(form.basicSalary),
        })
      ).data,
    onSuccess: (data) => {
      setTempPassword(data.temporaryPassword)
      queryClient.invalidateQueries({ queryKey: ['employees'] })
    },
    onError: (err) => setError(errorMessage(err)),
  })

  function submit(e: FormEvent) {
    e.preventDefault()
    setError('')
    mutation.mutate()
  }

  if (tempPassword) {
    return (
      <Modal title="Employee onboarded" onClose={onClose}>
        <p className="text-sm">Share these credentials with the new employee:</p>
        <div className="mt-3 rounded-lg bg-slate-100 p-4 font-mono text-sm dark:bg-slate-800">
          <p>Email: {form.email}</p>
          <p>Temporary password: {tempPassword}</p>
        </div>
        <p className="mt-3 text-xs text-slate-500">The employee should change this password after first login.</p>
        <Button className="mt-4 w-full" onClick={onClose}>Done</Button>
      </Modal>
    )
  }

  return (
    <Modal title="Onboard new employee" onClose={onClose}>
      <form onSubmit={submit} className="space-y-3">
        <div className="grid grid-cols-2 gap-3">
          <div>
            <Label>First name</Label>
            <Input required value={form.firstName} onChange={(e) => setForm({ ...form, firstName: e.target.value })} />
          </div>
          <div>
            <Label>Last name</Label>
            <Input required value={form.lastName} onChange={(e) => setForm({ ...form, lastName: e.target.value })} />
          </div>
        </div>
        <div>
          <Label>Email</Label>
          <Input type="email" required value={form.email} onChange={(e) => setForm({ ...form, email: e.target.value })} />
        </div>
        <div className="grid grid-cols-2 gap-3">
          <div>
            <Label>Role</Label>
            <Select value={form.role} onChange={(e) => setForm({ ...form, role: e.target.value })}>
              <option value="EMPLOYEE">Employee</option>
              <option value="MANAGER">Manager</option>
              <option value="HR">HR</option>
              <option value="ADMIN">Admin</option>
            </Select>
          </div>
          <div>
            <Label>Department</Label>
            <Select value={form.departmentId} onChange={(e) => setForm({ ...form, departmentId: Number(e.target.value) })}>
              {departments.map((d) => (
                <option key={d.id} value={d.id}>{d.name}</option>
              ))}
            </Select>
          </div>
        </div>
        <div className="grid grid-cols-2 gap-3">
          <div>
            <Label>Designation</Label>
            <Input required value={form.designation} onChange={(e) => setForm({ ...form, designation: e.target.value })} />
          </div>
          <div>
            <Label>Manager</Label>
            <Select value={form.managerId} onChange={(e) => setForm({ ...form, managerId: e.target.value })}>
              <option value="">— None —</option>
              {managers?.filter((m) => m.role === 'MANAGER' || m.role === 'ADMIN' || m.role === 'HR')
                .map((m) => (
                  <option key={m.id} value={m.id}>{m.firstName} {m.lastName}</option>
                ))}
            </Select>
          </div>
        </div>
        <div className="grid grid-cols-2 gap-3">
          <div>
            <Label>Joining date</Label>
            <Input type="date" required value={form.joiningDate} onChange={(e) => setForm({ ...form, joiningDate: e.target.value })} />
          </div>
          <div>
            <Label>Basic salary (monthly ₹)</Label>
            <Input type="number" required min={10000} value={form.basicSalary} onChange={(e) => setForm({ ...form, basicSalary: e.target.value })} />
          </div>
        </div>
        <div>
          <Label>Skills (comma-separated)</Label>
          <Input value={form.skills} onChange={(e) => setForm({ ...form, skills: e.target.value })} placeholder="Java, React, SQL" />
        </div>
        {error && <p className="rounded-lg bg-rose-50 px-3 py-2 text-xs text-rose-700 dark:bg-rose-500/10 dark:text-rose-400">{error}</p>}
        <Button type="submit" disabled={mutation.isPending} className="w-full">
          {mutation.isPending ? 'Onboarding…' : 'Onboard employee'}
        </Button>
      </form>
    </Modal>
  )
}

export default function Employees() {
  const { user } = useAuth()
  const [q, setQ] = useState('')
  const [page, setPage] = useState(0)
  const [showOnboard, setShowOnboard] = useState(false)

  const { data: departments } = useQuery({
    queryKey: ['departments'],
    queryFn: async () => (await api.get<Department[]>('/api/departments')).data,
  })

  const { data, isLoading } = useQuery({
    queryKey: ['employees', q, page],
    queryFn: async () =>
      (await api.get('/api/employees', { params: { q: q || undefined, page, size: 15 } })).data,
  })

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h1 className="text-xl font-bold">Employees</h1>
        {isHr(user?.role) && (
          <Button onClick={() => setShowOnboard(true)}>
            <UserPlus size={16} /> Onboard
          </Button>
        )}
      </div>

      <div className="relative max-w-sm">
        <Search size={16} className="absolute left-3 top-2.5 text-slate-400" />
        <Input
          className="pl-9"
          placeholder="Search by name, email or code…"
          value={q}
          onChange={(e) => {
            setQ(e.target.value)
            setPage(0)
          }}
        />
      </div>

      <Card>
        {isLoading ? (
          <Spinner />
        ) : data?.content?.length ? (
          <>
            <div className="overflow-x-auto">
              <table className="w-full text-sm">
                <thead>
                  <tr className="border-b border-slate-100 text-left text-xs uppercase tracking-wide text-slate-500 dark:border-slate-800">
                    <th className="px-5 py-3">Employee</th>
                    <th className="px-5 py-3">Department</th>
                    <th className="px-5 py-3">Designation</th>
                    <th className="px-5 py-3">Role</th>
                    <th className="px-5 py-3">Status</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-50 dark:divide-slate-800/50">
                  {data.content.map((e: EmployeeRow) => (
                    <tr key={e.id} className="hover:bg-slate-50 dark:hover:bg-slate-800/40">
                      <td className="px-5 py-3">
                        <Link to={`/employees/${e.id}`} className="font-medium text-indigo-600 hover:underline dark:text-indigo-400">
                          {e.firstName} {e.lastName}
                        </Link>
                        <p className="text-xs text-slate-500">{e.employeeCode} · {e.email}</p>
                      </td>
                      <td className="px-5 py-3">{e.departmentName}</td>
                      <td className="px-5 py-3">{e.designation}</td>
                      <td className="px-5 py-3"><Badge color="indigo">{e.role}</Badge></td>
                      <td className="px-5 py-3"><Badge color={statusColor(e.status)}>{e.status}</Badge></td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            <div className="flex items-center justify-between border-t border-slate-100 px-5 py-3 text-xs text-slate-500 dark:border-slate-800">
              <span>
                Page {data.number + 1} of {Math.max(data.totalPages, 1)} · {data.totalElements} employees
              </span>
              <div className="flex gap-2">
                <Button size="sm" variant="secondary" disabled={data.first} onClick={() => setPage(page - 1)}>Previous</Button>
                <Button size="sm" variant="secondary" disabled={data.last} onClick={() => setPage(page + 1)}>Next</Button>
              </div>
            </div>
          </>
        ) : (
          <EmptyState message="No employees found" />
        )}
      </Card>

      {showOnboard && departments && <OnboardModal departments={departments} onClose={() => setShowOnboard(false)} />}
    </div>
  )
}
