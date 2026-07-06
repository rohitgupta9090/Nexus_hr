import { useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Play, Plus, Printer } from 'lucide-react'
import { api, errorMessage } from '../lib/api'
import { useAuth, isHr } from '../lib/auth'
import { Badge, Button, Card, CardHeader, EmptyState, Modal, Spinner, statusColor } from '../components/ui'

interface PayrollRunRow {
  id: number
  year: number
  month: number
  status: string
  employeeCount: number
  totalGross?: number
  totalNet?: number
}

interface PayslipRow {
  id: number
  year: number
  month: number
  basic: number
  hra: number
  allowances: number
  gross: number
  taxDeduction: number
  pfDeduction: number
  unpaidLeaveDeduction: number
  netPay: number
  employeeName?: string
  employeeCode?: string
}

const monthName = (m: number) => new Date(2000, m - 1).toLocaleString('en', { month: 'long' })
const inr = (v?: number) => (v == null ? '—' : `₹${Number(v).toLocaleString('en-IN')}`)

function PayslipModal({ slip, onClose }: { slip: PayslipRow; onClose: () => void }) {
  return (
    <Modal title={`Payslip · ${monthName(slip.month)} ${slip.year}`} onClose={onClose}>
      <div className="space-y-2 text-sm" id="payslip-print">
        {slip.employeeName && (
          <p className="font-medium">{slip.employeeName} <span className="text-slate-500">({slip.employeeCode})</span></p>
        )}
        <table className="w-full">
          <tbody>
            <tr><td className="py-1.5 text-slate-500">Basic</td><td className="text-right">{inr(slip.basic)}</td></tr>
            <tr><td className="py-1.5 text-slate-500">HRA</td><td className="text-right">{inr(slip.hra)}</td></tr>
            <tr><td className="py-1.5 text-slate-500">Allowances</td><td className="text-right">{inr(slip.allowances)}</td></tr>
            <tr className="border-t border-slate-200 font-medium dark:border-slate-700">
              <td className="py-1.5">Gross</td><td className="text-right">{inr(slip.gross)}</td>
            </tr>
            <tr><td className="py-1.5 text-slate-500">Income tax</td><td className="text-right text-rose-600">−{inr(slip.taxDeduction)}</td></tr>
            <tr><td className="py-1.5 text-slate-500">Provident fund</td><td className="text-right text-rose-600">−{inr(slip.pfDeduction)}</td></tr>
            {slip.unpaidLeaveDeduction > 0 && (
              <tr><td className="py-1.5 text-slate-500">Unpaid leave</td><td className="text-right text-rose-600">−{inr(slip.unpaidLeaveDeduction)}</td></tr>
            )}
            <tr className="border-t-2 border-slate-300 text-base font-bold dark:border-slate-600">
              <td className="py-2">Net pay</td><td className="text-right text-emerald-600">{inr(slip.netPay)}</td>
            </tr>
          </tbody>
        </table>
        <Button variant="secondary" className="w-full" onClick={() => window.print()}>
          <Printer size={15} /> Print / Save as PDF
        </Button>
      </div>
    </Modal>
  )
}

function HrPayroll() {
  const queryClient = useQueryClient()
  const [error, setError] = useState('')
  const [openRun, setOpenRun] = useState<PayrollRunRow | null>(null)

  const { data: runs, isLoading } = useQuery({
    queryKey: ['payroll', 'runs'],
    queryFn: async () => (await api.get<PayrollRunRow[]>('/api/payroll/runs')).data,
  })

  const { data: runSlips } = useQuery({
    queryKey: ['payroll', 'run', openRun?.id],
    queryFn: async () => (await api.get<PayslipRow[]>(`/api/payroll/runs/${openRun!.id}/payslips`)).data,
    enabled: !!openRun,
  })

  const createRun = useMutation({
    mutationFn: () => {
      const now = new Date()
      return api.post('/api/payroll/runs', { year: now.getFullYear(), month: now.getMonth() + 1 })
    },
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['payroll'] }),
    onError: (e) => setError(errorMessage(e)),
  })

  const processRun = useMutation({
    mutationFn: (id: number) => api.post(`/api/payroll/runs/${id}/process`),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['payroll'] }),
    onError: (e) => setError(errorMessage(e)),
  })

  return (
    <Card>
      <CardHeader
        title="Payroll runs"
        subtitle="Create a run for the current month, then process it to generate payslips"
        action={
          <Button size="sm" onClick={() => { setError(''); createRun.mutate() }}>
            <Plus size={15} /> New run
          </Button>
        }
      />
      {error && <p className="mx-5 mt-3 rounded-lg bg-rose-50 px-3 py-2 text-xs text-rose-700 dark:bg-rose-500/10 dark:text-rose-400">{error}</p>}
      {isLoading ? (
        <Spinner />
      ) : runs?.length ? (
        <div className="overflow-x-auto">
          <table className="w-full text-sm">
            <thead>
              <tr className="border-b border-slate-100 text-left text-xs uppercase tracking-wide text-slate-500 dark:border-slate-800">
                <th className="px-5 py-3">Period</th>
                <th className="px-5 py-3">Status</th>
                <th className="px-5 py-3">Employees</th>
                <th className="px-5 py-3">Total net</th>
                <th className="px-5 py-3" />
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-50 dark:divide-slate-800/50">
              {runs.map((r) => (
                <tr key={r.id}>
                  <td className="px-5 py-3 font-medium">{monthName(r.month)} {r.year}</td>
                  <td className="px-5 py-3"><Badge color={statusColor(r.status)}>{r.status}</Badge></td>
                  <td className="px-5 py-3">{r.employeeCount || '—'}</td>
                  <td className="px-5 py-3">{inr(r.totalNet)}</td>
                  <td className="px-5 py-3 text-right">
                    {r.status === 'DRAFT' ? (
                      <Button size="sm" onClick={() => processRun.mutate(r.id)} disabled={processRun.isPending}>
                        <Play size={14} /> Process
                      </Button>
                    ) : (
                      <Button size="sm" variant="secondary" onClick={() => setOpenRun(r)}>View payslips</Button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      ) : (
        <EmptyState message="No payroll runs yet" />
      )}

      {openRun && (
        <Modal title={`Payslips · ${monthName(openRun.month)} ${openRun.year}`} onClose={() => setOpenRun(null)}>
          <div className="max-h-96 space-y-1 overflow-y-auto">
            {runSlips?.map((s) => (
              <div key={s.id} className="flex items-center justify-between rounded-lg px-2 py-1.5 text-sm hover:bg-slate-50 dark:hover:bg-slate-800">
                <span>{s.employeeName} <span className="text-xs text-slate-500">({s.employeeCode})</span></span>
                <span className="font-medium">{inr(s.netPay)}</span>
              </div>
            ))}
          </div>
        </Modal>
      )}
    </Card>
  )
}

export default function Payroll() {
  const { user } = useAuth()
  const [openSlip, setOpenSlip] = useState<PayslipRow | null>(null)

  const { data: salary } = useQuery({
    queryKey: ['payroll', 'salary'],
    queryFn: async () => (await api.get('/api/payroll/salary/me')).data,
  })

  const { data: slips, isLoading } = useQuery({
    queryKey: ['payroll', 'payslips'],
    queryFn: async () => (await api.get<PayslipRow[]>('/api/payroll/payslips/me')).data,
  })

  return (
    <div className="space-y-4">
      <h1 className="text-xl font-bold">Payroll</h1>

      {salary?.gross && (
        <div className="grid grid-cols-2 gap-4 lg:grid-cols-4">
          <Card className="p-4"><p className="text-xs text-slate-500">Basic</p><p className="mt-1 text-lg font-bold">{inr(salary.basic)}</p></Card>
          <Card className="p-4"><p className="text-xs text-slate-500">HRA</p><p className="mt-1 text-lg font-bold">{inr(salary.hra)}</p></Card>
          <Card className="p-4"><p className="text-xs text-slate-500">Allowances</p><p className="mt-1 text-lg font-bold">{inr(salary.allowances)}</p></Card>
          <Card className="p-4"><p className="text-xs text-slate-500">Monthly gross</p><p className="mt-1 text-lg font-bold text-indigo-600 dark:text-indigo-400">{inr(salary.gross)}</p></Card>
        </div>
      )}

      {isHr(user?.role) && <HrPayroll />}

      <Card>
        <CardHeader title="My payslips" subtitle="Click a row for the full breakdown" />
        {isLoading ? (
          <Spinner />
        ) : slips?.length ? (
          <div className="divide-y divide-slate-50 dark:divide-slate-800/50">
            {slips.map((s) => (
              <button
                key={s.id}
                onClick={() => setOpenSlip(s)}
                className="flex w-full items-center justify-between px-5 py-3 text-left text-sm hover:bg-slate-50 dark:hover:bg-slate-800/40"
              >
                <span className="font-medium">{monthName(s.month)} {s.year}</span>
                <span className="text-slate-500">Gross {inr(s.gross)}</span>
                <span className="font-semibold text-emerald-600">{inr(s.netPay)}</span>
              </button>
            ))}
          </div>
        ) : (
          <EmptyState message="No payslips yet — they appear after HR processes a payroll run" />
        )}
      </Card>

      {openSlip && <PayslipModal slip={openSlip} onClose={() => setOpenSlip(null)} />}
    </div>
  )
}
