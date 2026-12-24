let signedOut = () => {};
/** Runs `fn` when the server no longer knows who is signed in. */
export const onSignedOut = (fn) => (signedOut = fn);

/** Calls the shop's API.  Errors carry the server's own wording. */
export async function api(path, { method = "GET", body } = {}) {
  const options = { method };
  if (method !== "GET") {
    options.headers = { "Content-Type": "application/json" };
    options.body = JSON.stringify(body ?? {});
  }
  let response;
  try {
    response = await fetch(`/api${path}`, options);
  } catch {
    throw new Error("Cannot reach the shop. Check your connection and try again.");
  }
  // 401 from sign-in only means a wrong password.
  if (response.status === 401 && path !== "/auth/login") signedOut();
  const data = await response.json().catch(() => null);
  if (!response.ok || data === null) throw new Error(data?.error || "Something went wrong. Please try again.");
  return data;
}
