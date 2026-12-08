const test = require('node:test')
const assert = require('node:assert/strict')
const { createSseParser, parseEventBlock } = require('../src/utils/sseParser.cjs')

test('parses a Spring SSE JSON event', () => {
  assert.deepEqual(parseEventBlock('event:content\ndata:{"type":"content","content":"空闲 12 个"}'), {
    event: 'content',
    data: { type: 'content', content: '空闲 12 个' }
  })
})

test('handles chunks split across event boundaries and CRLF', () => {
  const events = []
  const parser = createSseParser(event => events.push(event))
  parser.push('event:status\r\ndata:{"type":"sta')
  parser.push('tus","content":"查询中"}\r\n\r\nevent:done\ndata:{"type":"done"}\n\n')
  parser.finish()
  assert.deepEqual(events.map(item => item.event), ['status', 'done'])
  assert.equal(events[0].data.content, '查询中')
})

test('ignores comments and empty blocks', () => {
  assert.equal(parseEventBlock(': heartbeat'), null)
  assert.equal(parseEventBlock('event:status'), null)
})
