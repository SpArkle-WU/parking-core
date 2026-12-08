'use strict'

function parseEventBlock(block) {
  const lines = block.split('\n')
  let event = 'message'
  const data = []
  lines.forEach(line => {
    if (line.startsWith('event:')) event = line.slice(6).trim()
    if (line.startsWith('data:')) data.push(line.slice(5).trimStart())
  })
  if (!data.length) return null
  const payload = data.join('\n')
  try {
    return { event, data: JSON.parse(payload) }
  } catch (error) {
    return { event, data: payload }
  }
}

function createSseParser(onEvent) {
  let buffer = ''
  return {
    push(chunk) {
      buffer += chunk.replace(/\r\n/g, '\n')
      let boundary = buffer.indexOf('\n\n')
      while (boundary >= 0) {
        const block = buffer.slice(0, boundary)
        buffer = buffer.slice(boundary + 2)
        const parsed = parseEventBlock(block)
        if (parsed) onEvent(parsed)
        boundary = buffer.indexOf('\n\n')
      }
    },
    finish() {
      const parsed = parseEventBlock(buffer)
      buffer = ''
      if (parsed) onEvent(parsed)
    }
  }
}

module.exports = { createSseParser, parseEventBlock }
