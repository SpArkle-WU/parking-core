// Validate the external Elasticsearch kNN knowledge path without invoking an LLM.
// Requires Node 18+, AI_DASHSCOPE_API_KEY and a reachable Elasticsearch instance.
const assert = require('node:assert/strict')

const esBase = (process.env.PARKOPS_ELASTICSEARCH_URL || 'http://127.0.0.1:9201').replace(/\/+$/, '')
const indexPrefix = process.env.PARKOPS_ELASTICSEARCH_INDEX || 'parkops-knowledge-smoke'
if (!/^[a-z0-9][a-z0-9_-]{0,100}$/.test(indexPrefix)) throw new Error('PARKOPS_ELASTICSEARCH_INDEX is invalid')
const apiKey = process.env.AI_DASHSCOPE_API_KEY
const embeddingModel = process.env.PARKOPS_EMBEDDING_MODEL || 'text-embedding-v4'
const embeddingUrl = process.env.PARKOPS_EMBEDDING_URL ||
  'https://dashscope.aliyuncs.com/api/v1/services/embeddings/text-embedding/text-embedding'
if (!apiKey || apiKey.startsWith('configure-')) throw new Error('AI_DASHSCOPE_API_KEY is missing')

function esHeaders(contentType = 'application/json') {
  const headers = { 'Content-Type': contentType }
  if (process.env.PARKOPS_ELASTICSEARCH_API_KEY) {
    headers.Authorization = `ApiKey ${process.env.PARKOPS_ELASTICSEARCH_API_KEY}`
  } else if (process.env.PARKOPS_ELASTICSEARCH_USERNAME) {
    const credentials = `${process.env.PARKOPS_ELASTICSEARCH_USERNAME}:${process.env.PARKOPS_ELASTICSEARCH_PASSWORD || ''}`
    headers.Authorization = `Basic ${Buffer.from(credentials).toString('base64')}`
  }
  return headers
}

async function request(url, options = {}) {
  let response
  try {
    response = await fetch(url, { ...options, signal: AbortSignal.timeout(30000) })
  } catch (error) {
    throw new Error(`${options.method || 'GET'} ${url}: ${error.message}`)
  }
  const text = await response.text()
  let body = {}
  try { body = text ? JSON.parse(text) : {} } catch { body = { raw: text } }
  if (!response.ok) throw new Error(`${options.method || 'GET'} ${url}: HTTP ${response.status}`)
  return body
}

async function embed(texts) {
  const body = await request(embeddingUrl, {
    method: 'POST',
    headers: { Authorization: `Bearer ${apiKey}`, 'Content-Type': 'application/json' },
    body: JSON.stringify({ model: embeddingModel, input: { texts } })
  })
  const vectors = body?.output?.embeddings?.map(item => item.embedding)
  assert.ok(Array.isArray(vectors) && vectors.length === texts.length, 'Embedding count mismatch')
  assert.ok(vectors.every(vector => Array.isArray(vector) && vector.length > 0), 'Embedding vector is empty')
  return vectors
}

async function main() {
  // Always use an isolated, exact-name index; this script must not replace an existing index.
  const index = `${indexPrefix}-${Date.now()}-${require('node:crypto').randomBytes(4).toString('hex')}`
  let created = false
  try {
  const documents = [
    { title: '停车运维规程', section: '烟感故障', content: '烟感设备故障时，先确认设备在线状态，再通知人工现场复核。', source: 'smoke.md', version: 'smoke-v1' },
    { title: '道闸操作规程', section: '抬杆异常', content: '道闸抬杆异常时，检查控制器和安全回路。', source: 'smoke.md', version: 'smoke-v1' },
    { title: '告警处置规程', section: '活动告警', content: '活动告警需要保留事件证据并记录人工处置结果。', source: 'smoke.md', version: 'smoke-v1' }
  ]
  const vectors = await embed(documents.map(item => `${item.title}\n${item.section}\n${item.content}`))
  const dimensions = vectors[0].length
  const mapping = { mappings: { properties: {
    title: { type: 'keyword' }, section: { type: 'keyword' }, content: { type: 'text' },
    source: { type: 'keyword' }, version: { type: 'keyword' }, citation: { type: 'keyword' },
    embedding: { type: 'dense_vector', dims: dimensions, index: true, similarity: 'cosine' }
  } } }
  await request(`${esBase}/${index}`, { method: 'PUT', headers: esHeaders(), body: JSON.stringify(mapping) })
  created = true
  const lines = []
  documents.forEach((document, item) => {
    lines.push(JSON.stringify({ index: { _index: index, _id: String(item) } }))
    lines.push(JSON.stringify({ ...document, citation: `${document.title} / ${document.section} / ${document.version} [${document.source}]`, embedding: vectors[item] }))
  })
  lines.push('')
  const bulk = await request(`${esBase}/_bulk?refresh=wait_for`, { method: 'POST', headers: esHeaders('application/x-ndjson'), body: lines.join('\n') })
  assert.equal(bulk.errors, false, 'Bulk indexing returned item errors')
  const query = (await embed(['烟感设备故障如何处置？']))[0]
  const search = await request(`${esBase}/${index}/_search`, {
    method: 'POST', headers: esHeaders(), body: JSON.stringify({ size: 2, min_score: 0.08,
      knn: { field: 'embedding', query_vector: query, k: 2, num_candidates: 10 } })
  })
  const hits = search?.hits?.hits || []
  assert.ok(hits.length > 0, 'kNN returned no hits')
  const top = hits[0]._source
  assert.ok(top.citation && top.source && top.version, 'kNN hit is missing evidence fields')
  console.log(`PASS elasticsearch knn hits=${hits.length} topCitation=${top.citation}`)
  } finally {
    if (created) await request(`${esBase}/${index}`, { method: 'DELETE', headers: esHeaders() })
  }
}

main().catch(error => {
  console.error(`FAIL elasticsearch smoke: ${error.message}`)
  process.exitCode = 1
})
