export interface Identity {
  uid: string;
}

export interface Account {
  disabled: boolean;
  customClaims?: Record<string, unknown>;
}

export interface AuthService {
  verifyIdToken(token: string, checkRevoked: true): Promise<Identity>;
  getUser(uid: string): Promise<Account>;
  setCustomUserClaims(
    uid: string,
    claims: Record<string, unknown>,
  ): Promise<void>;
}

const deniedCodes = new Set([
  "auth/argument-error",
  "auth/invalid-id-token",
  "auth/id-token-expired",
  "auth/id-token-revoked",
  "auth/user-disabled",
  "auth/user-not-found",
]);

function reply(
  status: number,
  code: string,
  refreshRequired?: boolean,
): Response {
  return Response.json(
    { code, ...(refreshRequired === undefined ? {} : { refreshRequired }) },
    { status, headers: { "Cache-Control": "no-store" } },
  );
}

// Dependencies are injected so authorization rules can be tested without secrets.
export function createHandler(getAuth: () => AuthService) {
  return async (request: Request): Promise<Response> => {
    if (request.method !== "POST") {
      const response = reply(405, "method_not_allowed");
      response.headers.set("Allow", "POST");
      return response;
    }
    const header = request.headers.get("Authorization") ?? "";
    const match = /^Bearer ([A-Za-z0-9_-]+\.[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+)$/i
      .exec(header);
    if (!match || header.length > 16384) return reply(401, "invalid_session");

    try {
      const auth = getAuth();
      const identity = await auth.verifyIdToken(match[1], true);
      // Never accept a UID or role from the request body or URL.
      const user = await auth.getUser(identity.uid);
      if (user.disabled) return reply(401, "invalid_session");
      const claims = user.customClaims ?? {};
      if (claims.role === "authenticated") {
        return reply(200, "access_ready", true);
      }
      // Do not overwrite a different role granted by an administrator.
      if (claims.role !== undefined) return reply(409, "role_conflict");
      await auth.setCustomUserClaims(identity.uid, {
        ...claims,
        role: "authenticated",
      });
      return reply(200, "access_ready", true);
    } catch (error) {
      const code =
        typeof error === "object" && error !== null && "code" in error
          ? String(error.code)
          : "";
      // Never return or log raw SDK errors: they may contain sensitive context.
      if (deniedCodes.has(code)) return reply(401, "invalid_session");
      return reply(503, "authorization_unavailable");
    }
  };
}
