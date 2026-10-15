import { type AuthService, createHandler } from "./handler.ts";

function equal(actual: unknown, expected: unknown) {
  if (JSON.stringify(actual) !== JSON.stringify(expected)) {
    throw new Error(
      `Expected ${JSON.stringify(expected)}, got ${JSON.stringify(actual)}`,
    );
  }
}
function fixture(
  options: {
    error?: string;
    disabled?: boolean;
    claims?: Record<string, unknown>;
    failWrite?: boolean;
  } = {},
) {
  const calls: unknown[] = [];
  const service: AuthService = {
    verifyIdToken(token, revoked) {
      calls.push(["verify", token, revoked]);
      if (options.error) return Promise.reject({ code: options.error });
      return Promise.resolve({ uid: "owner-a" });
    },
    getUser(uid) {
      calls.push(["get", uid]);
      return Promise.resolve({
        disabled: options.disabled ?? false,
        customClaims: options.claims,
      });
    },
    setCustomUserClaims(uid, claims) {
      if (options.failWrite) {
        return Promise.reject(new Error("sensitive-private-value"));
      }
      calls.push(["set", uid, claims]);
      return Promise.resolve();
    },
  };
  return { calls, handler: createHandler(() => service) };
}
function request(token = "a.b.c", body?: string) {
  return new Request("https://example.test/firebase-access?uid=victim", {
    method: "POST",
    headers: { Authorization: `Bearer ${token}` },
    body,
  });
}

Deno.test("only POST is accepted before initializing credentials", async () => {
  const f = fixture();
  const response = await f.handler(new Request("https://example.test"));
  equal(response.status, 405);
  equal(f.calls, []);
});
Deno.test("missing and malformed sessions cannot reach Firebase", async () => {
  const f = fixture();
  for (
    const token of ["", "not-a-jwt", "a.b.c d", "x".repeat(17000) + ".b.c"]
  ) {
    equal((await f.handler(request(token))).status, 401);
  }
  equal(f.calls, []);
});
for (
  const code of [
    "auth/invalid-id-token",
    "auth/id-token-expired",
    "auth/id-token-revoked",
    "auth/user-disabled",
    "auth/user-not-found",
    "auth/argument-error",
  ]
) {
  Deno.test(`${code} is rejected without reading or changing claims`, async () => {
    const f = fixture({ error: code });
    equal((await f.handler(request())).status, 401);
    equal(f.calls, [["verify", "a.b.c", true]]);
  });
}
Deno.test("body UID and requested role are ignored; other claims survive", async () => {
  const f = fixture({ claims: { feature: "preview" } });
  const response = await f.handler(
    request("a.b.c", JSON.stringify({ uid: "victim", role: "service_role" })),
  );
  equal(response.status, 200);
  equal(f.calls, [["verify", "a.b.c", true], ["get", "owner-a"], [
    "set",
    "owner-a",
    { feature: "preview", role: "authenticated" },
  ]]);
  equal(await response.json(), { code: "access_ready", refreshRequired: true });
  equal(response.headers.get("cache-control"), "no-store");
});
Deno.test("already authorized account does not rewrite claims", async () => {
  const f = fixture({ claims: { role: "authenticated" } });
  equal((await f.handler(request())).status, 200);
  equal(f.calls.length, 2);
});
Deno.test("different administrative role is not overwritten", async () => {
  const f = fixture({ claims: { role: "admin" } });
  equal((await f.handler(request())).status, 409);
  equal(f.calls.length, 2);
});
Deno.test("account disabled after verification cannot be authorized", async () => {
  const f = fixture({ disabled: true });
  equal((await f.handler(request())).status, 401);
  equal(f.calls.length, 2);
});
Deno.test("upstream error does not reveal details or report success", async () => {
  const f = fixture({ failWrite: true });
  const response = await f.handler(request());
  equal(response.status, 503);
  equal(await response.json(), { code: "authorization_unavailable" });
});
