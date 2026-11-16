export function createUnauthorizedHandler({ auth, router, notify }) {
  let redirecting = false

  return async function handleUnauthorized() {
    const current = router.currentRoute.value
    if (redirecting || current.name === 'login') return

    redirecting = true
    auth.clear()
    notify('请先登录', 'error')
    try {
      await router.replace({ name: 'login', query: { redirect: current.fullPath } })
    } finally {
      redirecting = false
    }
  }
}
