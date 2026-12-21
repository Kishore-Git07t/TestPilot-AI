export type Scenario = {category:string;input:number;expected:number;source:string;origin:string;review:string}
export type Operation = {method:string;path:string;parameters:unknown[];secured:boolean;responses:Record<string,unknown>;requestSchema:unknown}
export type OrderStep = {title:string;method:string;path:string;body:string;expected:number}
export type Project = {id:string;name:string;contract:{version:string;operations:Operation[]};operation:number;scenarios:Scenario[];fixtureOperation:number;orderSteps:OrderStep[]}
export type SampleResult = {source:string;check:{schema:string;verdict:'PASS'|'FAIL'|'UNVERIFIED';reason:string}}
export type Finding = {scenario:Scenario;actual:number|null;body:string;contentType:string;micros:number;schema:string;verdict:string;reason:string}
export type Run = {id:string;projectId:string;started:string;target:string;operation:number;findings:Finding[]}
export type Report = {evidence:{tool:string;fact:string}[];hypothesis:string;nextCheck:string}

export async function api<T>(path='', method='GET', body?:Blob, key?:string):Promise<T> {
  const response = await fetch('/api/projects'+path, {
    method, body, headers:{'X-TestPilot':'local','Content-Type':'application/octet-stream',
      ...(key ? {'X-Workspace-Key':key} : {})}
  })
  if (response.status === 401) throw new Error('Workspace key required')
  const text = await response.text()
  if(!response.ok) throw new Error(text && !text.startsWith('{') && text.length < 160 ? text : 'Request failed. Check the local workspace and try again.')
  return (text ? JSON.parse(text) : undefined) as T
}

export const pathOf = (project:Project) => '/' + project.id
export const time = (run:Run) => new Date(run.started).toLocaleString()
export const label = (target:string) => target === 'LOCAL_ORDERS' ? 'Order lifecycle' : target === 'LOCAL' ? 'Healthy fixture' : 'Simulated defect'
export function download(run:Run) {
  downloadJson('testpilot-'+run.id+'.json',run)
}
export function downloadJson(filename:string,data:unknown) {
  const file = new Blob([JSON.stringify(data,null,2)], {type:'application/json'})
  const link = document.createElement('a')
  link.href = URL.createObjectURL(file)
  link.download = filename
  link.click()
  setTimeout(()=>URL.revokeObjectURL(link.href),1000)
}
