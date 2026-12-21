import type {Project,Run} from './api'

type Evidence = {
  runId:string
  actual:number
  verdict:'PASS'|'FAIL'|'UNVERIFIED'
  schema:string
}
export type ResponseCoverage = {code:number; checks:number; latest?:Evidence}

function source(path:string,method:string,status:number){
  const pointer=path.replaceAll('~','~0').replaceAll('/','~1')
  return '#/paths/'+pointer+'/'+method.toLowerCase()+'/responses/'+status
}

// History arrives newest first. A single Orders run can span several operations.
export function coverage(project:Project,history:Run[],target='ALL'){
  const runs=history.filter(run=>run.projectId===project.id&&(target==='ALL'||run.target===target))
  const bySource=new Map<string,ResponseCoverage>()
  const operations=project.contract.operations.map(({path,method,responses},index)=>{
    const codes=Object.keys(responses).filter(code=>/^[1-5][0-9]{2}$/.test(code)).sort().map(key=>{
      const row:ResponseCoverage={code:Number(key),checks:0}
      bySource.set(source(path,method,row.code),row)
      return row
    })
    return {index,method,path,codes}
  })
  let blocked=0, errors=0, excluded=0
  for(const run of runs){
    // Prefer the last observation if a run checks the same response more than once.
    for(const finding of [...run.findings].reverse()){
      const {scenario,actual,verdict,schema}=finding
      if(verdict==='BLOCKED'){blocked++;continue}
      if(verdict==='EXECUTION_ERROR'){errors++;continue}
      const row=bySource.get(scenario.source)
      if(!row||row.code!==scenario.expected||scenario.review||actual===null||
        !Number.isInteger(actual)||actual<100||actual>599||
        (verdict!=='PASS'&&verdict!=='FAIL'&&verdict!=='UNVERIFIED')){
        excluded++
        continue
      }
      row.checks++
      row.latest??={runId:run.id,actual,verdict,schema}
    }
  }
  const codes=operations.flatMap(op=>op.codes)
  const tested=codes.filter(row=>row.latest)
  const totals={
    runs:runs.length,
    operations:operations.length,
    exercised:operations.filter(op=>op.codes.some(row=>row.latest)).length,
    responses:codes.length,
    checked:tested.length,
    gaps:codes.length-tested.length,
    passed:tested.filter(row=>row.latest?.verdict==='PASS').length,
    failed:tested.filter(row=>row.latest?.verdict==='FAIL').length,
    unverified:tested.filter(row=>row.latest?.verdict==='UNVERIFIED').length,
    statusOnly:tested.filter(row=>row.latest?.verdict==='PASS'&&row.latest.schema==='NOT_DOCUMENTED').length,
    blocked,errors,excluded
  }
  return {target,totals,operations}
}

// Exclude contract text, request/response data, IDs and user-supplied names from this summary.
export function coverageExport(report:ReturnType<typeof coverage>){
  return {
    target:report.target,totals:report.totals,
    scope:'Retained local history. Latest completed verdict per operation and expected status.',
    operations:report.operations.map(op=>({
      number:op.index+1,method:op.method,
      responses:op.codes.map(({code,checks,latest})=>({
        expected:code,checks,actual:latest?.actual??null,
        verdict:latest?.verdict??'UNTESTED',schema:latest?.schema??'NOT_RUN'
      }))
    }))
  }
}
