const GUEST_SESSION_KEY = "partytuneGuestSession";

async function request(path, options = {}) {
  let response;
  try {
    response = await fetch(path, options);
  } catch (error) {
    throw new Error("Não foi possível acessar a festa. Verifique sua conexão e tente novamente.", { cause: error });
  }

  const data = await response.json().catch(() => null);
  if (!response.ok) {
    const error = new Error(data?.message || "Não foi possível entrar na festa. Confira o código e tente novamente.");
    error.status = response.status;
    error.code = data?.code;
    throw error;
  }
  return data;
}

export async function joinParty(partyCode, displayName) {
  return request("/api/v1/parties/guest-sessions", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ partyCode, displayName }),
  });
}

export async function getCurrentGuestSession() {
  const accessToken = localStorage.getItem(GUEST_SESSION_KEY);
  if (!accessToken) return null;

  try {
    const guest = await request("/api/v1/parties/guest-sessions/current", {
      headers: { "X-Guest-Session": accessToken },
    });
    return guest;
  } catch (error) {
    if (error.status === 401) {
      localStorage.removeItem(GUEST_SESSION_KEY);
    }
    throw error;
  }
}

export async function leaveParty() {
  const accessToken = localStorage.getItem(GUEST_SESSION_KEY);
  if (!accessToken) return;

  await request("/api/v1/parties/guest-sessions/current", {
    method: "DELETE",
    headers: { "X-Guest-Session": accessToken },
  });
  localStorage.removeItem(GUEST_SESSION_KEY);
}

export function saveGuestSession(session) {
  localStorage.setItem(GUEST_SESSION_KEY, session.accessToken);
}
