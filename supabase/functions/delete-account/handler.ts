import type { Auth } from "firebase-admin/auth";
export function createHandler(auth: () => Auth) {
  return async (req: Request): Promise<Response> => {
    const reply = (status: number, code: string, pending = false) => Response.json({code, pending}, {status});
    if (!["GET", "POST"].includes(req.method)) return reply(405, "method_not_allowed");
    const bearer = req.headers.get("Authorization")?.match(/^Bearer (.+)$/)?.[1];
    if (!bearer) return reply(401, "unauthorized");
    let uid: string;
    let authTime: number;
    try {
      const token = await auth().verifyIdToken(bearer, true);
      uid = token.uid;
      authTime = token.auth_time;
      if (!/^[A-Za-z0-9_-]{1,128}$/.test(uid)) return reply(400, "unsupported_uid");
    } catch { return reply(401, "unauthorized"); }
    const base = Deno.env.get("SUPABASE_URL")!;
    const key = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!;
    async function api(path: string, method = "GET", body?: unknown) {
      const response = await fetch(base + path, {
        method, headers: {Authorization: `Bearer ${key}`, apikey: key, "Content-Type": "application/json", Prefer: "resolution=ignore-duplicates"},
        body: body === undefined ? undefined : JSON.stringify(body),
      });
      if (!response.ok) throw new Error("cleanup_failed");
      return response;
    }
    try {
      if (req.method === "GET") {
        const rows = await (await api(`/rest/v1/account_deletions?firebase_uid=eq.${uid}&select=firebase_uid`)).json();
        return reply(200, "status", rows.length > 0);
      }
      if (!Number.isFinite(authTime) || Date.now()/1000-authTime > 300 || authTime > Date.now()/1000+60) return reply(401, "recent_login_required");
      // Lock writes first. Failures retain the marker so cleanup can be retried.
      await api("/rest/v1/account_deletions", "POST", {firebase_uid: uid});
      let offset = 0;
      while (true) {
        const rows: {foto_path: string}[] = await (await api(`/rest/v1/publicaciones?autor_uid=eq.${uid}&select=foto_path&order=id&limit=500&offset=${offset}`)).json();
        if (rows.length > 0) await api("/storage/v1/object/publicaciones", "DELETE", {prefixes: rows.map(row => row.foto_path)});
        if (rows.length < 500) break;
        offset += rows.length;
      }
      await api("/storage/v1/object/avatars", "DELETE", {prefixes: [`${uid}/avatar.jpg`]});
      await api(`/rest/v1/perfiles?firebase_uid=eq.${uid}`, "DELETE");
      await auth().deleteUser(uid);
      // Retain the non-public tombstone: stale tokens cannot recreate this profile.
      return reply(200, "deleted");
    } catch { return reply(503, "retry_deletion", true); }
  };
}
