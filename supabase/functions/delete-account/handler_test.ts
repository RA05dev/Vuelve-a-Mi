import { createHandler } from "./handler.ts";
import type { Auth } from "firebase-admin/auth";
function assert(value: unknown, message = "Assertion failed"): asserts value { if (!value) throw new Error(message); }
Deno.env.set("SUPABASE_URL", "https://test.invalid");
Deno.env.set("SUPABASE_SERVICE_ROLE_KEY", "test-secret");
const request = (method = "POST", token = "valid") => new Request("https://edge.invalid", {method, headers: token ? {Authorization: `Bearer ${token}`} : {}, ...(method === "POST" ? {body: JSON.stringify({uid: "victim"})} : {})});
Deno.test("rejects missing token without accessing admin", async () => {
 const response = await createHandler(() => {throw new Error("must not run");})(request("POST", ""));
 assert(response.status === 401);
});
Deno.test("rejects revoked token", async () => {
 const response = await createHandler(() => ({verifyIdToken: () => Promise.reject(new Error("revoked"))}) as unknown as Auth)(request());
 assert(response.status === 401);
});
Deno.test("rejects old authentication", async () => {
 const response = await createHandler(() => ({verifyIdToken: () => Promise.resolve({uid:"owner", auth_time:1})}) as unknown as Auth)(request());
 assert(response.status === 401);
});
Deno.test("deletes only verified caller, locks before cleanup and deletes Firebase last", async () => {
 const calls: string[] = [];
 const savedFetch = globalThis.fetch;
 globalThis.fetch = ((url: string | URL | Request, init?: RequestInit) => {
   calls.push(String(url));
   assert(!String(url).includes("victim") && !String(init?.body).includes("victim"));
   return Promise.resolve(new Response(String(url).includes("/rest/v1/publicaciones?") ? "[]" : "{}", {status:200}));
 }) as typeof fetch;
 try {
 const response = await createHandler(() => ({
 verifyIdToken: (_: string, revoked: boolean) => {assert(revoked); return Promise.resolve({uid:"owner",auth_time:Math.floor(Date.now()/1000)});},
 deleteUser: (uid: string) => {assert(uid === "owner"); calls.push("firebase"); return Promise.resolve();},
 }) as unknown as Auth)(request());
 assert(response.status === 200);
 assert(calls.length === 5 && calls[0].endsWith("account_deletions") && calls[1].includes("publicaciones?") && calls[2].includes("storage") && calls[3].includes("perfiles") && calls[4] === "firebase");
 } finally {globalThis.fetch = savedFetch;}
});
Deno.test("failed cleanup retains marker and Firebase account for retry", async () => {
 const savedFetch = globalThis.fetch;
 let calls = 0;
 globalThis.fetch = (() => Promise.resolve(new Response("{}", {status:++calls === 2 ? 500 : 200}))) as typeof fetch;
 try {
 const response = await createHandler(() => ({verifyIdToken: () => Promise.resolve({uid:"owner",auth_time:Math.floor(Date.now()/1000)}), deleteUser: () => {throw new Error("must not delete");}}) as unknown as Auth)(request());
 assert(response.status === 503 && calls === 2);
 } finally {globalThis.fetch = savedFetch;}
});
Deno.test("status can resume pending deletion without fresh authentication", async () => {
 const savedFetch = globalThis.fetch;
 globalThis.fetch = (() => Promise.resolve(Response.json([{firebase_uid:"owner"}]))) as typeof fetch;
 try {
 const response = await createHandler(() => ({verifyIdToken: () => Promise.resolve({uid:"owner",auth_time:1})}) as unknown as Auth)(request("GET"));
 assert(response.status === 200 && (await response.json()).pending);
 } finally {globalThis.fetch = savedFetch;}
});
