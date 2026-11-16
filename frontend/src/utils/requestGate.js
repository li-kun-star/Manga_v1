export function createRequestGate() {
  let latest = 0

  return {
    begin() {
      latest += 1
      const current = latest
      return () => current === latest
    },
    invalidate() {
      latest += 1
    }
  }
}
