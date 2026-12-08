// Historical databases can still return menus for removed modules.
const retiredComponents = [
  'tool/gen', 'business/appointment', 'business/carPackageAudit',
  'business/customerManager', 'business/customer', 'business/driveInfo',
  'business/driverInfo', 'test/driverInfo', 'test/driveInfo',
  'business/serviceItem', 'business/sickLeave', 'business/sickLeaveAudit',
  'business/leave', 'business/leaveAudit', 'business/statement', 'business/statementItem'
]

function filterRetiredRoutes(routes) {
  return routes.reduce((result, route) => {
    const component = route.component || ''
    if (retiredComponents.some(prefix => component === prefix || component.startsWith(prefix + '/'))) {
      return result
    }
    const activeRoute = { ...route }
    if (route.children && route.children.length) {
      activeRoute.children = filterRetiredRoutes(route.children)
      if (!activeRoute.children.length) return result
    }
    result.push(activeRoute)
    return result
  }, [])
}

module.exports = { filterRetiredRoutes }
