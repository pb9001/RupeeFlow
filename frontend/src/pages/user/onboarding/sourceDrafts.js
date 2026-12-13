export function blankSource() {
  return { key: crypto.randomUUID(), sourceName: '', expectedAmount: '', frequency: '' }
}

export function sourcePayload(row) {
  return {
    sourceName: row.sourceName.trim(),
    expectedAmount: row.expectedAmount === '' ? null : Number(row.expectedAmount),
    frequency: row.frequency,
  }
}

export function sourceKey(source) {
  return JSON.stringify([source.sourceName.trim(), source.expectedAmount, source.frequency])
}
