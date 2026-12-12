const BASE_URL = "/api/v1/multitune/groups";

function notifyGroupUpdated() {
  window.dispatchEvent(new Event("multitune-group-updated"));
}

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
        : data?.message || "Não foi possível concluir a operação no grupo.",
    );
    error.status = response.status;
    error.code = data?.code;
    throw error;
  }
  return data;
}

export async function getCurrentMultiTuneGroup(signal) {
  try {
    return await request("/current", { signal });
  } catch (error) {
    if (error.status === 404 && error.code === "GROUP_NOT_FOUND") {
      return null;
    }
    throw error;
  }
}

export async function createMultiTuneGroup(name) {
  const created = await request("", {
    method: "POST",
    body: JSON.stringify({ name }),
  });
  notifyGroupUpdated();
  return created;
}

export async function joinMultiTuneGroup(inviteCode) {
  const joined = await request("/join", {
    method: "POST",
    body: JSON.stringify({ inviteCode }),
  });
  notifyGroupUpdated();
  return joined;
}

export async function regenerateMultiTuneInviteCode() {
  const updated = await request("/current/invite-code", {
    method: "POST",
  });
  notifyGroupUpdated();
  return updated;
}

export async function leaveMultiTuneGroup() {
  await request("/current/members/me", {
    method: "DELETE",
  });
  notifyGroupUpdated();
}

export function getMultiTuneGroupParticipants(groupId, signal) {
  return request(`/${groupId}/participants`, { signal });
}
