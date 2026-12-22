const mineflayer = require('mineflayer');
const count = parseInt(process.argv[2] || '10', 10);
const port = parseInt(process.argv[3] || '25569', 10);
const host = process.argv[4] || '127.0.0.1';
const version = process.argv[5] || '1.21.11';
const bots = [];
for (let i = 0; i < count; i++) {
  const name = `anarchy_bot_${i}`;
  const bot = mineflayer.createBot({ username: name, host, port, version, auth: 'offline' });
  bot.on('spawn', () => console.log(`${name} spawned`));
  bot.on('error', (e) => console.error(`${name} error`, e.message));
  bot.on('end', (reason) => console.log(`${name} ended: ${reason}`));
  bots.push(bot);
}
setInterval(() => {}, 60000);
