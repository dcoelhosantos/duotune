const GUEST_SESSION_KEY = "partytuneGuestSession";

async function request(path, options = {}) {
  let response;
  try {
    response = await fetch(path, options);
  } catch (error) {
    if (error.name === "AbortError") throw error;
    throw new Error(
      "Não foi possível acessar a festa. Verifique sua conexão e tente novamente.",
      { cause: error },
    );
  }

  const data = await response.json().catch(() => null);
  if (!response.ok) {
    const error = new Error(
      data?.message ||
        "Não foi possível concluir a solicitação. Tente novamente.",
    );
    error.status = response.status;
    error.code = data?.code;
    throw error;
  }
  return data;
}

async function guestRequest(path, options = {}) {
  const accessToken = localStorage.getItem(GUEST_SESSION_KEY);
  if (!accessToken) {
    const error = new Error(
      "A sessão do convidado expirou. Entre novamente na festa.",
    );
    error.status = 401;
    error.code = "GUEST_SESSION_INVALID";
    throw error;
  }

  try {
    return await request(path, {
      ...options,
      headers: {
        ...(options.headers || {}),
        "X-Guest-Session": accessToken,
      },
    });
  } catch (error) {
    if (error.status === 401) {
      localStorage.removeItem(GUEST_SESSION_KEY);
    }
    throw error;
  }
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

  return guestRequest("/api/v1/parties/guest-sessions/current");
}

export async function leaveParty() {
  const accessToken = localStorage.getItem(GUEST_SESSION_KEY);
  if (!accessToken) return;

  try {
    await request("/api/v1/parties/guest-sessions/current", {
      method: "DELETE",
      headers: { "X-Guest-Session": accessToken },
    });
    localStorage.removeItem(GUEST_SESSION_KEY);
  } catch (error) {
    if (error.status === 401) {
      localStorage.removeItem(GUEST_SESSION_KEY);
      return;
    }
    throw error;
  }
}

export function saveGuestSession(session) {
  localStorage.setItem(GUEST_SESSION_KEY, session.accessToken);
}

export async function searchGuestTracks(query, { signal } = {}) {
  return guestRequest(
    `/api/v1/parties/guest-sessions/current/tracks/search?q=${encodeURIComponent(query)}`,
    { signal },
  );
}

export async function getGuestRoom({ signal } = {}) {
  return guestRequest("/api/v1/parties/guest-sessions/current/room", {
    signal,
  });
}

export async function submitGuestTrackRequest(trackId) {
  return guestRequest("/api/v1/parties/guest-sessions/current/requests", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ trackId }),
  });
}

export async function submitGuestPhoto(image) {
  const form = new FormData();
  form.append("image", image);
  return guestRequest("/api/v1/parties/guest-sessions/current/photos", {
    method: "POST",
    body: form,
  });
}

export async function listGuestTrackRequests({ signal } = {}) {
  return guestRequest("/api/v1/parties/guest-sessions/current/requests", {
    signal,
  });
}
