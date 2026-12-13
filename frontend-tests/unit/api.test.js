import { beforeEach, describe, expect, it, vi } from "vitest";
import { api, readCsrfCookie, request } from "../../src/main/resources/static/js/api.js";

describe("api helpers", () => {
  beforeEach(() => {
    vi.restoreAllMocks();
    document.cookie = "XSRF-TOKEN=; expires=Thu, 01 Jan 1970 00:00:00 GMT; path=/";
  });

  it("reads CSRF cookie values cleanly", () => {
    expect(readCsrfCookie("")).toBe("");
    expect(readCsrfCookie("other=1; XSRF-TOKEN=abc%20123")).toBe("abc 123");
  });

  it("fetches CSRF token before mutating requests when cookie is absent", async () => {
    const fetchMock = vi.fn()
      .mockResolvedValueOnce(new Response(JSON.stringify({ token: "csrf-1" }), { status: 200 }))
      .mockResolvedValueOnce(new Response(JSON.stringify({ id: 1 }), { status: 201 }));
    vi.stubGlobal("fetch", fetchMock);

    await expect(api.post("/api/users", { name: "A" })).resolves.toEqual({ id: 1 });
    expect(fetchMock).toHaveBeenNthCalledWith(1, "/api/auth/csrf", { credentials: "same-origin" });
    expect(fetchMock).toHaveBeenNthCalledWith(2, "/api/users", expect.objectContaining({
      method: "POST",
      credentials: "same-origin",
      headers: { "Content-Type": "application/json", "X-XSRF-TOKEN": "csrf-1" },
      body: '{"name":"A"}'
    }));
  });

  it("uses existing CSRF cookie or handles csrf fetch failure gracefully", async () => {
    document.cookie = "XSRF-TOKEN=cookie-tok; path=/";
    const fetchOk = vi.fn().mockResolvedValue(new Response(JSON.stringify({ id: 2 }), { status: 200 }));
    vi.stubGlobal("fetch", fetchOk);
    await expect(api.put("/api/users/2", { name: "B" })).resolves.toEqual({ id: 2 });
    expect(fetchOk).toHaveBeenCalledWith("/api/users/2", expect.objectContaining({
      headers: { "Content-Type": "application/json", "X-XSRF-TOKEN": "cookie-tok" }
    }));

    document.cookie = "XSRF-TOKEN=; expires=Thu, 01 Jan 1970 00:00:00 GMT; path=/";
    const fetchFallback = vi.fn()
      .mockRejectedValueOnce(new Error("csrf down"))
      .mockResolvedValueOnce(new Response(null, { status: 204 }));
    vi.stubGlobal("fetch", fetchFallback);
    await expect(api.delete("/api/users/1")).resolves.toBeNull();

    const fetchEmptyToken = vi.fn()
      .mockResolvedValueOnce(new Response(JSON.stringify({}), { status: 200 }))
      .mockResolvedValueOnce(new Response(JSON.stringify({ status: "COMPLETED" }), { status: 200 }));
    vi.stubGlobal("fetch", fetchEmptyToken);
    await expect(api.patch("/api/tasks/1/status", { status: "COMPLETED" })).resolves.toEqual({ status: "COMPLETED" });
  });

  it("performs GET requests and handles server/JSON/network errors", async () => {
    vi.stubGlobal("fetch", vi.fn().mockResolvedValue(new Response(JSON.stringify([{ id: 1 }]), { status: 200 })));
    await expect(api.get("/api/users")).resolves.toEqual([{ id: 1 }]);

    vi.stubGlobal("fetch", vi.fn().mockResolvedValue(
      new Response(JSON.stringify({ message: "Invalid", fieldErrors: { name: "Required" } }), { status: 400 })
    ));
    await expect(request("/api/users")).rejects.toMatchObject({
      message: "Invalid", status: 400, fieldErrors: { name: "Required" }
    });

    vi.stubGlobal("fetch", vi.fn().mockResolvedValue(new Response("", { status: 500 })));
    await expect(request("/api/users")).rejects.toMatchObject({
      message: "Request failed with status 500", status: 500, fieldErrors: {}
    });

    vi.stubGlobal("fetch", vi.fn().mockResolvedValue(new Response("not-json", { status: 200 })));
    await expect(request("/api/users")).rejects.toThrow("invalid response");

    vi.stubGlobal("fetch", vi.fn().mockRejectedValue(new Error("offline")));
    await expect(request("/api/users")).rejects.toThrow("Network error");
  });
});
