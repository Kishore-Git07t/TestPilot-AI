import {useMemo,useState} from 'react'
import {ArrowUpRight,ChevronDown,CircleCheck,CircleDashed,CircleX,Download,HelpCircle} from 'lucide-react'
import {downloadJson,label,time} from './api'
import type {Project,Run} from './api'
import {coverage,coverageExport} from './coverage'
import type {ResponseCoverage} from './coverage'

type Props={
  project:Project
  history:Run[]
  openRun:(run:Run)=>void
  inspect:(index:number,status?:number)=>void
}

function Metric({title,count,total}:{title:string;count:number;total:number}){
  return <div className="coverage-metric">
    <small>{title}</small>
    <strong>{count} / {total}</strong>
    <progress value={count} max={total||1} aria-label={title}/>
  </div>
}

function outcome(row:ResponseCoverage){
  if(!row.latest)return 'Untested'
  if(row.latest.verdict==='FAIL')return 'Failed'
  if(row.latest.verdict==='UNVERIFIED')return 'Unverified'
  return row.latest.schema==='NOT_DOCUMENTED'?'Status only':'Passed'
}

export function CoveragePanel({project,history,openRun,inspect}:Props){
  const [target,setTarget]=useState('ALL')
  const [gapsOnly,setGapsOnly]=useState(false)
  const [selection,setSelection]=useState('')
  const report=useMemo(()=>coverage(project,history,target),[project,history,target])
  const {totals,operations}=report
  const targets=Array.from(new Set(history.map(run=>run.target)))
  const visible=operations.filter(op=>!gapsOnly||op.codes.some(row=>!row.latest))

  return <section className="coverage">
    <div className="card coverage-head">
      <div className="resulthead">
        <h2>API coverage</h2>
        <div className="coverage-tools">
          <label className="select">
            <select aria-label="Coverage environment" value={target} onChange={event=>{
              setTarget(event.target.value);setSelection('')
            }}>
              <option value="ALL">All environments</option>
              {targets.map(value=><option key={value} value={value}>{label(value)}</option>)}
            </select><ChevronDown/>
          </label>
          <button onClick={()=>downloadJson('testpilot-coverage.json',coverageExport(report))}><Download/>Export summary</button>
        </div>
      </div>
      <div className="coverage-metrics">
        <Metric title="Operations exercised" count={totals.exercised} total={totals.operations}/>
        <Metric title="Responses checked" count={totals.checked} total={totals.responses}/>
        <div className="coverage-metric">
          <small>Latest completed checks</small>
          <div className="coverage-counts">
            <span className="ok">{totals.passed} passed</span>
            <span className="bad">{totals.failed} failed</span>
            <span>{totals.unverified} unverified</span>
          </div>
          <small>{totals.statusOnly} status-only {totals.statusOnly===1?'pass':'passes'}</small>
        </div>
      </div>
      <p>Based on {totals.runs} retained {totals.runs===1?'run':'runs'}. Each operation and expected status counts once, even if the check failed. Sample checks are excluded.</p>
      {(totals.blocked+totals.errors+totals.excluded)>0&&<p>Excluded findings · {totals.blocked} blocked · {totals.errors} execution errors · {totals.excluded} unmatched</p>}
    </div>
    <div className="card coverage-list">
      <div className="resulthead">
        <h2>Documented responses <span>{totals.gaps} untested</span></h2>
        <label><input type="checkbox" checked={gapsOnly} onChange={event=>{
          setGapsOnly(event.target.checked);setSelection('')
        }}/>Untested only</label>
      </div>
      <p>Select a status to see its latest run or try a synthetic sample.</p>
      {!visible.length&&<p className="coverage-empty">No untested numeric response codes in this view.</p>}
      {visible.map(op=>{
        const rows=op.codes.filter(row=>!gapsOnly||!row.latest)
        const key=(row:ResponseCoverage)=>op.index+'-'+row.code
        const selected=rows.find(row=>selection===key(row))
        const evidence=selected?.latest
        const run=evidence&&history.find(r=>r.id===evidence.runId&&r.projectId===project.id)
        return <article className="coverage-op" key={op.index}>
          <div className="coverage-line">
            <div><small>#{op.index+1}</small><em className={op.method}>{op.method}</em><code>{op.path}</code></div>
            <div className="coverage-codes">
              {rows.map(row=>{
                const verdict=row.latest?.verdict
                const Icon=verdict==='PASS'?CircleCheck:verdict==='FAIL'?CircleX:verdict?HelpCircle:CircleDashed
                return <button key={row.code} className={verdict??'untested'} aria-expanded={row===selected}
                  aria-label={op.method+' '+op.path+' '+row.code+' '+outcome(row)}
                  onClick={()=>setSelection(row===selected?'':key(row))}>
                  <Icon/>{row.code} <span>{outcome(row)}</span>
                </button>
              })}
              {!op.codes.length&&<button onClick={()=>inspect(op.index)}>No numeric codes · Inspect contract</button>}
            </div>
          </div>
          {selected&&<div className="coverage-detail">
            <div><strong>Expected {selected.code} · {outcome(selected)}</strong>
              {run&&evidence?<p>Received {evidence.actual} · {label(run.target)} · {time(run)} · {selected.checks} completed {selected.checks===1?'check':'checks'}</p>:
              <p>No completed check for this response. Samples do not increase coverage.</p>}</div>
            {run?<button onClick={()=>openRun(run)}>Open run<ArrowUpRight/></button>:
              <button onClick={()=>inspect(op.index,selected.code)}>Try sample<ArrowUpRight/></button>}
          </div>}
        </article>
      })}
    </div>
  </section>
}
