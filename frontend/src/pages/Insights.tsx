import { useQuery } from '@tanstack/react-query'
import { Link } from 'react-router-dom'
import { AlertTriangle, BrainCircuit, Gauge, GraduationCap, Sparkles } from 'lucide-react'
import { api } from '../lib/api'
import { Badge, Card, CardHeader, Spinner, StatCard, statusColor } from '../components/ui'

interface Insight {
  employeeId: number
  employeeName: string
  department?: string
  designation?: string
  attritionRisk: number
  riskLevel: string
  engagementScore: number
  skillGaps: string[]
  recommendation: string
}

interface OrgInsights {
  totalAnalyzed: number
  highRiskCount: number
  mediumRiskCount: number
  avgEngagement: number
  topSkillGaps: { skill: string; employeesMissing: number }[]
  insights: Insight[]
  narrative: string
  llmEnabled: boolean
}

export default function Insights() {
  const { data, isLoading } = useQuery({
    queryKey: ['ai', 'insights'],
    queryFn: async () => (await api.get<OrgInsights>('/api/ai/insights')).data,
    staleTime: 5 * 60_000,
  })

  if (isLoading || !data) return <Spinner />

  return (
    <div className="space-y-4">
      <div>
        <h1 className="flex items-center gap-2 text-xl font-bold">
          <BrainCircuit className="text-indigo-500" size={22} /> AI Workforce Insights
        </h1>
        <p className="text-sm text-slate-500 dark:text-slate-400">
          Explainable attrition-risk and engagement scoring across {data.totalAnalyzed} active employees
          {data.llmEnabled ? ' · narrative by LLM' : ' · rule-based engine'}
        </p>
      </div>

      <div className="grid grid-cols-2 gap-4 lg:grid-cols-4">
        <StatCard label="Analyzed" value={data.totalAnalyzed} icon={<BrainCircuit size={18} />} />
        <StatCard label="High risk" value={data.highRiskCount} sub="attrition risk ≥ 60%" icon={<AlertTriangle size={18} />} />
        <StatCard label="Medium risk" value={data.mediumRiskCount} sub="35–59%" icon={<Gauge size={18} />} />
        <StatCard label="Avg engagement" value={`${data.avgEngagement}/100`} icon={<Sparkles size={18} />} />
      </div>

      <Card className="border-indigo-200 bg-gradient-to-br from-indigo-50 to-white p-5 dark:border-indigo-500/30 dark:from-indigo-500/10 dark:to-slate-900">
        <div className="flex items-start gap-3">
          <Sparkles className="mt-0.5 shrink-0 text-indigo-500" size={18} />
          <div>
            <p className="text-sm font-semibold text-indigo-900 dark:text-indigo-200">Executive summary</p>
            <p className="mt-1 text-sm leading-relaxed text-indigo-950/80 dark:text-indigo-100/80">{data.narrative}</p>
          </div>
        </div>
      </Card>

      <div className="grid gap-4 lg:grid-cols-3">
        <Card className="lg:col-span-2">
          <CardHeader title="Attrition risk ranking" subtitle="Click an employee for the full factor breakdown" />
          <div className="max-h-[480px] divide-y divide-slate-50 overflow-y-auto dark:divide-slate-800/50">
            {data.insights.map((i) => (
              <Link
                key={i.employeeId}
                to={`/employees/${i.employeeId}`}
                className="flex items-center justify-between gap-4 px-5 py-3 hover:bg-slate-50 dark:hover:bg-slate-800/40"
              >
                <div className="min-w-0">
                  <p className="truncate text-sm font-medium">{i.employeeName}</p>
                  <p className="truncate text-xs text-slate-500">{i.designation} · {i.department}</p>
                </div>
                <div className="flex shrink-0 items-center gap-3">
                  <div className="w-28">
                    <div className="h-1.5 rounded-full bg-slate-100 dark:bg-slate-800">
                      <div
                        className={`h-1.5 rounded-full ${i.attritionRisk >= 60 ? 'bg-rose-500' : i.attritionRisk >= 35 ? 'bg-amber-500' : 'bg-emerald-500'}`}
                        style={{ width: `${i.attritionRisk}%` }}
                      />
                    </div>
                  </div>
                  <span className="w-9 text-right text-sm font-semibold">{i.attritionRisk}%</span>
                  <Badge color={statusColor(i.riskLevel)}>{i.riskLevel}</Badge>
                </div>
              </Link>
            ))}
          </div>
        </Card>

        <Card>
          <CardHeader title="Skill gaps" subtitle="Most-missed department skills" action={<GraduationCap size={18} className="text-indigo-500" />} />
          <div className="space-y-3 p-5">
            {data.topSkillGaps.length === 0 && <p className="text-sm text-slate-500">No skill gaps detected</p>}
            {data.topSkillGaps.map((g) => (
              <div key={g.skill}>
                <div className="flex justify-between text-xs">
                  <span className="font-medium">{g.skill}</span>
                  <span className="text-slate-500">{g.employeesMissing} employee(s)</span>
                </div>
                <div className="mt-1 h-1.5 rounded-full bg-slate-100 dark:bg-slate-800">
                  <div
                    className="h-1.5 rounded-full bg-indigo-500"
                    style={{ width: `${Math.min(100, (g.employeesMissing / data.totalAnalyzed) * 100 * 2)}%` }}
                  />
                </div>
              </div>
            ))}
          </div>
        </Card>
      </div>
    </div>
  )
}
