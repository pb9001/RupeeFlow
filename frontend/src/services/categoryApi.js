import { listReader } from './financialReads'
import { api } from './api'

export const getCategories = listReader('/categories')

export async function createCategory(fields) {
  const { data } = await api.post('/categories', fields)
  if (!data?.id) throw new Error('Could not confirm the created category.')
  return data
}

export async function updateCategory(id, fields) {
  const { data } = await api.put(`/categories/${id}`, fields)
  if (!data?.id) throw new Error('Could not confirm the updated category.')
  return data
}

export async function deleteCategory(id) {
  await api.delete(`/categories/${id}`)
}
