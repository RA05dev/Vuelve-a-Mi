import { cert, getApps, initializeApp } from "firebase-admin/app";
import { getAuth } from "firebase-admin/auth";
import { createHandler } from "./handler.ts";

const PROJECT_ID = "vuelve-a-mi";

function firebaseAuth() {
  let app = getApps().find((candidate) => candidate.name === "firebase-access");
  if (!app) {
    const encoded = Deno.env.get("FIREBASE_SERVICE_ACCOUNT_B64");
    if (!encoded) throw new Error("Missing server configuration");
    const account = JSON.parse(atob(encoded));
    if (
      account.type !== "service_account" || account.project_id !== PROJECT_ID ||
      typeof account.client_email !== "string" ||
      typeof account.private_key !== "string"
    ) throw new Error("Invalid server configuration");
    app = initializeApp({
      projectId: PROJECT_ID,
      credential: cert({
        projectId: PROJECT_ID,
        clientEmail: account.client_email,
        privateKey: account.private_key,
      }),
    }, "firebase-access");
  }
  return getAuth(app);
}

Deno.serve(createHandler(firebaseAuth));
