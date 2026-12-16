import test from 'node:test'
import assert from 'node:assert/strict'
import { validateReportBlob } from '../src/services/validateReportBlob.js'

test('CSV downloads require the exact header and media type', async () => {
  const header = 'Date,Type,Category,Description,Amount'
  for (const ending of ['', '\n', '\r\n']) {
    await validateReportBlob('csv', new Blob(['\uFEFF', header, ending]), 'Text/Csv; charset=UTF-8')
  }
  await assert.rejects(validateReportBlob('csv', new Blob([header + 'Extra\n']), 'text/csv'), /valid CSV/)
  await assert.rejects(validateReportBlob('csv', new Blob([header]), 'text/csv-extra'), /valid CSV/)
})

test('PDF download rejects mismatched responses and accepts the next valid response', async () => {
  await assert.rejects(validateReportBlob('pdf', 'error', 'application/pdf'), /not a file/)
  await assert.rejects(validateReportBlob('pdf', new Blob(['error']), 'application/pdf'), /valid PDF/)
  await assert.rejects(validateReportBlob('pdf', new Blob(['%PDF-1.4']), 'application/pdf-extra'), /valid PDF/)
  await validateReportBlob('pdf', new Blob(['%PDF-1.4']), 'application/pdf')
})
