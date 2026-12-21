import test from 'node:test'
import assert from 'node:assert/strict'
import {coverage,coverageExport} from './src/coverage.ts'

const project={
  id:'demo',name:'private-project',
  contract:{operations:[
    {method:'GET',path:'/a~b/{id}',responses:{200:{},404:{}}},
    {method:'DELETE',path:'/a~b/{id}',responses:{204:null}},
    {method:'POST',path:'/unmapped',responses:{}}
  ]}
}
function finding(method,expected,actual=expected,verdict='PASS',schema='MATCH'){
  return {actual,verdict,schema,body:'private-body',reason:'private-reason',
    scenario:{expected,source:'#/paths/~1a~0b~1{id}/'+method+'/responses/'+expected,review:''}}
}
const ok=finding('get',200)
const missing=finding('get',404)
const mismatch=finding('get',404,200,'FAIL')
function run(findings,overrides={}){
  return {id:'private-run',projectId:'demo',target:'LOCAL',operation:0,findings,...overrides}
}

test('empty history keeps all explicit expectations and includes operations without numeric codes',()=>{
  const report=coverage(project,[])
  assert.equal(report.totals.operations,3)
  assert.equal(report.totals.exercised,0)
  assert.equal(report.totals.gaps,3)
  assert.equal(report.operations[2].codes.length,0)
})

test('escaped contract references distinguish methods across a multi-operation run',()=>{
  const deleted=finding('delete',204,204,'PASS','NOT_DOCUMENTED')
  const report=coverage(project,[run([ok,ok,deleted,missing])])
  assert.equal(report.totals.exercised,2)
  assert.equal(report.totals.checked,3)
  assert.equal(report.totals.passed,3)
  assert.equal(report.totals.statusOnly,1)
  assert.equal(report.operations[0].codes[0].checks,2)
})

test('counts a mismatch against its expected status and keeps newest completed evidence',()=>{
  const report=coverage(project,[run([missing,mismatch],{id:'new'}),run([missing])])
  assert.equal(report.totals.checked,1)
  assert.equal(report.totals.failed,1)
  assert.equal(report.totals.passed,0)
  assert.equal(report.operations[0].codes[0].latest,undefined)
  assert.equal(report.operations[0].codes[1].latest.runId,'new')
  assert.equal(report.operations[0].codes[1].latest.actual,200)
})

test('filters environment and project before counting runs',()=>{
  const other=run([missing],{projectId:'other'})
  const defect=run([mismatch],{target:'LOCAL_DEFECT'})
  const report=coverage(project,[other,defect,run([ok])],'LOCAL')
  assert.equal(report.totals.runs,1)
  assert.equal(report.totals.checked,1)
  assert.equal(report.totals.failed,0)
  assert.equal(coverage(project,[other]).totals.runs,0)
})

test('blocked, incomplete and mismatched references cannot fill gaps',()=>{
  const report=coverage(project,[run([
    finding('get',200,null,'BLOCKED'),finding('get',200,null,'EXECUTION_ERROR'),
    finding('get',200,null),finding('put',200),finding('get',500),
    {...ok,scenario:{...ok.scenario,expected:404}},
    {...ok,scenario:{...ok.scenario,review:'quarantined'}}
  ])])
  assert.equal(report.totals.checked,0)
  assert.equal(report.totals.blocked,1)
  assert.equal(report.totals.errors,1)
  assert.equal(report.totals.excluded,5)
})

test('unverified is a completed check and a later blocked attempt cannot replace it',()=>{
  const report=coverage(project,[run([finding('get',200,null,'BLOCKED')]),
    run([finding('get',200,200,'UNVERIFIED','UNSUPPORTED')])])
  assert.equal(report.totals.checked,1)
  assert.equal(report.totals.passed,0)
  assert.equal(report.totals.unverified,1)
})

test('summary keeps numeric evidence without paths, raw data, project names or IDs',()=>{
  const summary=coverageExport(coverage(project,[run([ok])]))
  assert.equal(summary.operations[0].responses[1].verdict,'UNTESTED')
  assert.equal(summary.operations[0].responses[0].actual,200)
  assert.doesNotMatch(JSON.stringify(summary),/private-|a~b|unmapped|#\/paths|demo/)
})
