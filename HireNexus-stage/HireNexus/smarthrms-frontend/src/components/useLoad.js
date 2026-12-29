import { useEffect, useEffectEvent, useState } from 'react'
import { errorText } from '../api/axios'

export function useLoad(fn, deps = []) {
  const [version, setVersion] = useState(0)
  const [result, setResult] = useState(null)
  const load = useEffectEvent(fn)
  const matches = result && result.version === version &&
    result.deps.length === deps.length && deps.every((value, i) => Object.is(value, result.deps[i]))

  useEffect(() => {
    let alive = true
    const snapshot = [...deps]
    async function run() {
      try {
        const data = await load()
        if (alive) setResult({ data, error: '', version, deps: snapshot })
      } catch (e) {
        if (alive) setResult({ data: null, error: errorText(e), version, deps: snapshot })
      }
    }
    run()
    return () => { alive = false }
    // Callers explicitly supply the values that invalidate their request.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [...deps, version])

  return {
    data: matches ? result.data : null,
    error: matches ? result.error : '',
    loading: !matches,
    reload: () => setVersion(v => v + 1)
  }
}
