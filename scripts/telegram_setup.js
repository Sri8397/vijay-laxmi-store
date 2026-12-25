"use strict";

/**
 * Finds the chat id for the order alerts and sends a test message.
 *   node --env-file=.env scripts/telegram_setup.js
 */

const token = process.env.TELEGRAM_BOT_TOKEN;
const chatId = process.env.TELEGRAM_CHAT_ID;

async function call(method, body) {
  const res = await fetch(`https://api.telegram.org/bot${token}/${method}`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(body ?? {}),
  });
  const answer = await res.json();
  if (!answer.ok) throw new Error(answer.description);
  return answer.result;
}

(async () => {
  if (!token) return console.log("Add TELEGRAM_BOT_TOKEN to .env first. @BotFather in Telegram gives you one.");
  if (chatId) {
    await call("sendMessage", { chat_id: chatId, text: "Vijay Laxmi shop: order alerts are working." });
    return console.log("Test message sent. Check Telegram.");
  }
  const chats = new Map();
  for (const update of await call("getUpdates")) {
    const chat = (update.message ?? update.my_chat_member)?.chat;
    if (chat) chats.set(chat.id, chat.title || [chat.first_name, chat.last_name].filter(Boolean).join(" "));
  }
  if (!chats.size) return console.log("No messages yet. Open your bot in Telegram, send it any message, then run this again.");
  for (const [id, name] of chats) console.log(`TELEGRAM_CHAT_ID=${id}   (${name})`);
  console.log("Put the right line in .env, then run this again to send a test message.");
})().catch((error) => console.log(`Telegram said no: ${error.message}`));
