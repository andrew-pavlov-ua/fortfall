// RakNet unconnected ping (what a Bedrock client sends to list a server).
const dgram = require('dgram')
const MAGIC = Buffer.from('00ffff00fefefefefdfdfdfd12345678', 'hex')
const s = dgram.createSocket('udp4')
const pkt = Buffer.concat([Buffer.from([0x01]), Buffer.alloc(8), MAGIC, Buffer.alloc(8)])
s.on('message', m => { console.log(m[0] === 0x1c ? 'PONG ' + m.slice(35).toString() : 'unexpected ' + m[0]); process.exit(0) })
setTimeout(() => { console.log('NO RESPONSE'); process.exit(1) }, 4000)
s.send(pkt, +(process.env.BEDROCK_PORT || 19132), '127.0.0.1')
