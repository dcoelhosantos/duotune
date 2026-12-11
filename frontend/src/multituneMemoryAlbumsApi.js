const BASE_URL = "/api/v1/multitune/groups/current/albums";

async function request(path = "", options = {}) {
  const token = localStorage.getItem("accessToken");
  const isFormData =
    typeof FormData !== "undefined" && options.body instanceof FormData;
  const headers = {
    ...(token ? { Authorization: `Bearer ${token}` } : {}),
    ...(!isFormData && options.body ? { "Content-Type": "application/json" } : {}),
    ...options.headers,
  };

  let response;
  try {
    response = await fetch(`${BASE_URL}${path}`, { ...options, headers });
  } catch (error) {
    if (error.name === "AbortError") throw error;
    throw new Error(
      "Não foi possível acessar os álbuns do grupo. Verifique sua conexão e tente novamente.",
      { cause: error },
    );
  }

  const data = await response.json().catch(() => null);
  if (!response.ok) {
    const error = new Error(
      response.status === 401
        ? "Sua sessão expirou. Entre novamente para acessar os álbuns."
        : data?.message || "Não foi possível concluir a operação no álbum.",
    );
    error.status = response.status;
    error.code = data?.code;
    throw error;
  }
  return data;
}

export function listMultiTuneAlbums(signal) {
  return request("", { signal });
}

export function createMultiTuneAlbum(name) {
  return request("", { method: "POST", body: JSON.stringify({ name }) });
}

export function listMultiTuneAlbumPhotos(albumId, signal) {
  return request(`/${albumId}/photos`, { signal });
}

export function uploadMultiTuneAlbumPhoto(albumId, image) {
  const body = new FormData();
  body.append("image", image);
  return request(`/${albumId}/photos`, { method: "POST", body });
}

export function listMultiTunePhotoMessages(albumId, photoId, signal) {
  return request(`/${albumId}/photos/${photoId}/messages`, { signal });
}

export function createMultiTunePhotoMessage(albumId, photoId, content) {
  return request(`/${albumId}/photos/${photoId}/messages`, {
    method: "POST",
    body: JSON.stringify({ content }),
  });
}
