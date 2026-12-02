async function request(path = "", options = {}) {
  const token = localStorage.getItem("accessToken");
  const headers = {
    ...(token ? { Authorization: `Bearer ${token}` } : {}),
    ...options.headers,
  };
  if (options.body && !headers["Content-Type"]) {
    headers["Content-Type"] = "application/json";
  }

  let response;
  try {
    response = await fetch(`/api/v1/parties${path}`, {
      ...options,
      headers,
    });
  } catch (error) {
    if (error.name === "AbortError") throw error;
    throw new Error(
      "Não foi possível comunicar com o servidor da festa. Verifique sua conexão e tente novamente.",
      { cause: error },
    );
  }

  const data = await response.json().catch(() => null);
  if (!response.ok) {
    const error = new Error(
      response.status === 401
        ? "Sua sessão expirou. Entre novamente para gerenciar a festa."
        : data?.message || "Não foi possível concluir a operação da festa.",
    );
    error.status = response.status;
    error.code = data?.code;
    throw error;
  }
  return data;
}

export async function getActiveParty(signal) {
  try {
    return await request("/active", { signal });
  } catch (error) {
    if (error.status === 404 && error.code === "PARTY_NOT_FOUND") {
      return null;
    }
    throw error;
  }
}

export async function createParty() {
  return request("", { method: "POST" });
}

export async function closeParty(playlistName) {
  const trimmed = playlistName?.trim();
  const options = { method: "DELETE" };
  if (trimmed) {
    options.body = JSON.stringify({ playlistName: trimmed });
  }
  return request("/active", options);
}

export async function listPendingPartyTrackRequests(signal) {
  try {
    return await request("/active/requests?status=PENDING", { signal });
  } catch (error) {
    if (error.status === 404 && error.code === "PARTY_NOT_FOUND") {
      return [];
    }
    throw error;
  }
}

export async function acceptPartyTrackRequest(requestId) {
  return request(`/active/requests/${requestId}/accept`, {
    method: "POST",
  });
}

export async function rejectPartyTrackRequest(requestId) {
  return request(`/active/requests/${requestId}/reject`, {
    method: "POST",
  });
}

export async function listPendingPartyPhotos(signal) {
  try {
    return await request("/active/photos/pending", { signal });
  } catch (error) {
    if (error.status === 404 && error.code === "PARTY_NOT_FOUND") return [];
    throw error;
  }
}

export async function moderatePartyPhoto(photoId, action) {
  return request(`/active/photos/${photoId}/${action}`, { method: "POST" });
}

export async function listPartyAlbums(signal) {
  return request("/albums", { signal });
}

export async function getPartyAlbum(partyId, signal) {
  return request(`/albums/${partyId}`, { signal });
}
