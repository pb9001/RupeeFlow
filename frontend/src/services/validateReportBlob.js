export async function validateReportBlob(type, data, contentType) {
  const mime = contentType.split(';', 1)[0].trim().toLowerCase()
  if (!(data instanceof Blob)) throw new Error('The report download was not a file.')

  if (type === 'pdf') {
    const signature = await data.slice(0, 5).text()
    if (mime !== 'application/pdf' || !signature.startsWith('%PDF-')) {
      throw new Error('The server did not return a valid PDF report. You can retry the download.')
    }
  } else {
    const header = (await data.slice(0, 256).text()).replace(/^\uFEFF/, '')
    if (mime !== 'text/csv' || header.split(/\r?\n/, 1)[0] !== 'Date,Type,Category,Description,Amount') {
      throw new Error('The server did not return a valid CSV report. You can retry the download.')
    }
  }
}
