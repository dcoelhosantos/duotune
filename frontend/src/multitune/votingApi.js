const BASE_URL = "/api/v1/multitune/room/proposals";

async function request(path = "", options = {}) {
  const token = localStorage.getItem("accessToken");
  const headers = {
    ...(token ? { Authorization: `Bearer ${token}` } : {}),
    ...(options.body ? { "Content-Type": "application/json" } : {}),
    ...options.headers,
  };

  let response;
  try {
    response = await fetch(`${BASE_URL}${path}`, {
      ...options,
      headers,
    });
  } catch (error) {
    if (error.name === "AbortError") throw error;
    throw new Error(
      "Não foi possível conectar ao servidor do MultiTune. Verifique sua conexão e tente novamente.",
      { cause: error },
    );
  }

  if (response.status === 204) return null;
  const data = await response.json().catch(() => null);
  if (!response.ok) {
    const error = new Error(
      response.status === 401
        ? "Sua sessão expirou. Entre novamente para continuar."
        : data?.message || "Não foi possível concluir a operação na votação.",
    );
    error.status = response.status;
    error.code = data?.code;
    throw error;
  }
  return data;
}

export function listTrackProposals(status = null, signal) {
  const query = status ? `?status=${encodeURIComponent(status)}` : "";
  return request(query, { signal });
}

export function proposeTrack(trackId) {
  return request("", {
    method: "POST",
    body: JSON.stringify({ trackId }),
  });
}

export function castTrackVote(proposalId, choice) {
  return request(`/${proposalId}/votes`, {
    method: "POST",
    body: JSON.stringify({ choice }),
  });
}
