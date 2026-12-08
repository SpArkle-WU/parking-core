const test = require('node:test')
const assert = require('node:assert/strict')
const { filterRetiredRoutes } = require('../src/utils/retiredRoutes')

test('removes retired businesses and their historical aliases', () => {
  const components = [
    'business/appointment/index', 'business/carPackageAudit/todo',
    'business/customerManager/index', 'business/driveInfo/index',
    'test/driverInfo/index', 'business/serviceItem/index',
    'business/sickLeaveAudit/sickLeaveDone', 'business/leaveAudit/todo',
    'business/sickLeave/doneList', 'business/leave/index',
    'business/statement/index', 'business/statementItem/index'
  ]
  assert.deepEqual(filterRetiredRoutes(components.map(component => ({ component }))), [])
})

test('keeps parking orders, billing, inspection and shared workflow pages', () => {
  const routes = [
    'parking/order/index', 'business/parkingSpot/index', 'parking/billingRule/index',
    'parking/inspectionOrder/index', 'business/bpmnInfo/index',
    'business/statementReport/index'
  ].map(component => ({ component }))
  assert.deepEqual(filterRetiredRoutes(routes), routes)
})

test('removes historical generator pages and their empty parent', () => {
  assert.deepEqual(filterRetiredRoutes([
    { component: 'Layout', children: [{ component: 'tool/gen/index' }] },
    { component: 'tool/gen' }
  ]), [])
})

test('preserves sibling tools, parking pages and route metadata without mutation', () => {
  const routes = [{
    component: 'Layout', path: '/tool', meta: { title: 'Tools' },
    children: [
      { component: 'tool/gen/index' },
      { component: 'tool/swagger/index', path: 'swagger' },
      { component: 'business/parkingGarage/index', path: 'garage' }
    ]
  }]
  const before = JSON.stringify(routes)
  const active = filterRetiredRoutes(routes)
  assert.equal(active[0].children.length, 2)
  assert.equal(active[0].children[1].path, 'garage')
  assert.equal(active[0].meta.title, 'Tools')
  assert.equal(JSON.stringify(routes), before)
})

test('keeps external links and similarly named active components', () => {
  const routes = [{ path: 'https://example.com' }, { component: 'tool/general/index' }]
  assert.deepEqual(filterRetiredRoutes(routes), routes)
})

test('prunes nested empty groups and accepts an empty menu', () => {
  assert.deepEqual(filterRetiredRoutes([]), [])
  assert.deepEqual(filterRetiredRoutes([{
    component: 'Layout', children: [{
      component: 'ParentView', children: [{ component: 'tool/gen/editTable' }]
    }]
  }]), [])
})
