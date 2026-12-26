"use strict";
const {onValueWritten} = require("firebase-functions/v2/database");
const {onSchedule} = require("firebase-functions/v2/scheduler");
const {initializeApp} = require("firebase-admin/app");
const {getDatabase} = require("firebase-admin/database");
const {getMessaging} = require("firebase-admin/messaging");
const config = require("./config");

const dbURL = new URL(config.databaseUrl);
if (config.databaseUrl.includes("YOUR-DATABASE") ||
    dbURL.protocol !== "https:" ||
    !/\.(firebaseio\.com|firebasedatabase\.app)$/.test(dbURL.hostname) ||
    dbURL.username || dbURL.password || dbURL.port || dbURL.search || dbURL.hash || dbURL.pathname !== "/") {
  throw new Error("Set the actual Firebase Realtime Database URL in functions/config.js");
}
const instance = dbURL.hostname.split(".")[0];
initializeApp({databaseURL: config.databaseUrl});
const db = () => getDatabase();
const familyRef = family => db().ref("families").child(family);
const common = {region: config.region, maxInstances: 1, timeoutSeconds: 60, retry: false};
const eventId = (kind, device, value) => `${kind}:${device}:${value}`;
const validId = s => typeof s === "string" && /^[a-zA-Z0-9_-]{1,128}$/.test(s);
function deviceName(d) { return typeof d.name === "string" ? d.name.slice(0,80) : "Thiết bị của con"; }
function activeDevice(d) { return d && d.childUid && !d.release; }

async function getTokens(family) {
  const rows=(await familyRef(family).child("pushTokens").limitToFirst(10).get()).val()||{};
  const now = Date.now();
  return Object.entries(rows).filter(([,v]) => v && typeof v.token === "string" && v.token.length <= 4096 &&
      typeof v.updatedAt === "number" && now-v.updatedAt < 30*86400000);
}
async function push(family, tokens, data) {
  if (!tokens.length) return;
  const result = await getMessaging().sendEachForMulticast({
    tokens: tokens.map(([,v])=>v.token),
    data: {...data,family},
    android: {priority: "high", ttl: 15*60*1000}
  });
  // Permanently invalid registrations are removed; do not log token values.
  for(let i=0;i<result.responses.length;i++){
    const code=result.responses[i].error?.code;
    if(code==="messaging/registration-token-not-registered"||code==="messaging/invalid-registration-token"){
      const [id,v]=tokens[i];
      await familyRef(family).child("pushTokens").child(id).transaction(current =>
        current && current.token === v.token ? null : undefined);
    }
  }
}

// Only a new request is sent; clearing it is not a notification.
exports.notifyRequest = onValueWritten({
  ...common, instance, ref: "/families/{family}/devices/{device}/request"
}, async event=>{
  const {family,device}=event.params;
  const incoming=event.data.after.val();
  if(!incoming||!validId(incoming.id)||incoming.id===event.data.before.val()?.id)return;
  const d=(await familyRef(family).child("devices").child(device).get()).val();
  if(!activeDevice(d)||d.request?.id!==incoming.id||!Number.isInteger(incoming.minutes)||incoming.minutes<1||incoming.minutes>120)return;
  await push(family,await getTokens(family),{
    kind:"request",event:eventId("request",device,incoming.id),name:deviceName(d),minutes:String(incoming.minutes)
  });
});

// The state subpath avoids reacting to every heartbeat field; verify the current grant matches.
exports.notifyExpiry = onValueWritten({
  ...common, instance, ref: "/families/{family}/devices/{device}/status/state"
},async event=>{
  const {family,device}=event.params;
  if(event.data.after.val()!=="expired"||event.data.before.val()==="expired")return;
  const d=(await familyRef(family).child("devices").child(device).get()).val();
  const token=d?.grant?.token;
  if(!activeDevice(d)||!validId(token)||d.status?.state!=="expired"||d.status?.grantToken!==token)return;
  await push(family,await getTokens(family),{
    kind:"expired",event:eventId("expired",device,token),name:deviceName(d)
  });
});

// OPTIONAL deployment: a server-side offline check every five minutes.
// Intended for a private family project, not a shared service for many households.
exports.notifyOffline = onSchedule({
  region:config.region, schedule:"every 5 minutes", maxInstances:1, timeoutSeconds:60, retryCount:0
},async ()=>{
  const families=(await db().ref("families").limitToFirst(100).get()).val()||{};
  const now=Date.now();
  for(const [family,f] of Object.entries(families)){
    if(!validId(family)||!f)continue;
    const tokens=await getTokens(family);
    if(!tokens.length)continue;
    for(const [device,d] of Object.entries(f.devices||{}).slice(0,100)){
      const seen=d?.status?.lastSeen;
      if(!validId(device)||!activeDevice(d)||!Number.isSafeInteger(seen)||seen<=0||now-seen<120000)continue;
      // Re-read before claiming the notification so a fresh heartbeat doesn't falsely mark it offline.
      const latest=(await familyRef(family).child("devices").child(device).get()).val();
      if(!activeDevice(latest)||latest?.status?.lastSeen!==seen)continue;
      const claim=await familyRef(family).child("pushState").child("offline").child(device)
        .transaction(old=>old===seen?undefined:seen);
      if(claim.committed)await push(family,tokens,{
        kind:"offline",event:eventId("offline",device,String(seen)),name:deviceName(latest)
      });
    }
  }
});
