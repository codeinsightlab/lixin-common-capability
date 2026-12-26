export default async function request({ url, method, data }) {
  const response = await fetch(url, { method, headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(data) })
  if (!response.ok) throw new Error(String(response.status))
  return response.json()
}
