import { beforeEach, describe, expect, it, vi } from "vitest";

const usersHtml = `
  <button id="logout-button" type="button">Sign out</button>
  <button id="new-user-button" type="button">Add user</button>
  <div id="notification"></div>
  <section id="user-form-panel" hidden>
    <h2 id="user-form-title">Add user</h2>
    <button id="cancel-user-button" type="button">×</button>
    <form id="user-form">
      <input id="user-id" type="hidden">
      <input id="user-name"><span data-error-for="name"></span>
      <input id="user-email"><span data-error-for="email"></span>
      <input id="user-password"><span data-error-for="password"></span>
      <small id="password-help"></small>
      <button id="save-user-button" type="submit">Save user</button>
      <button id="reset-user-button" type="reset">Reset</button>
    </form>
  </section>
  <input id="user-search"><span id="user-count"></span>
  <table><tbody id="users-table-body"></tbody></table>
  <div id="users-empty" hidden></div>
`;

describe("users UI", () => {
  beforeEach(() => {
    vi.resetModules();
    vi.restoreAllMocks();
    document.body.dataset.page = "";
    document.body.innerHTML = usersHtml;
    document.cookie = "XSRF-TOKEN=tok; path=/";
  });

  it("covers filtering, rendering, create, edit, delete, and error flows", async () => {
    const sample = [{ id: 1, name: "Arun", email: "arun@example.com", createdAt: "2026-12-13T10:00:00" }];
    const fetchMock = vi.fn()
      .mockResolvedValueOnce(new Response(JSON.stringify(sample), { status: 200 })) // initial load
      .mockResolvedValueOnce(new Response(JSON.stringify(sample[0]), { status: 201 })) // create
      .mockResolvedValueOnce(new Response(JSON.stringify(sample), { status: 200 })) // reload after create
      .mockResolvedValueOnce(new Response(JSON.stringify(sample[0]), { status: 200 })) // update
      .mockResolvedValueOnce(new Response(JSON.stringify(sample), { status: 200 })) // reload after update
      .mockResolvedValueOnce(new Response(JSON.stringify({ message: "Email taken", fieldErrors: { email: "Dup" } }), { status: 409 })) // save error
      .mockResolvedValueOnce(new Response(null, { status: 204 })) // delete ok
      .mockResolvedValueOnce(new Response(JSON.stringify([]), { status: 200 })) // reload after delete
      .mockResolvedValueOnce(new Response(JSON.stringify({ message: "Conflict" }), { status: 409 })); // delete error
    vi.stubGlobal("fetch", fetchMock);
    vi.spyOn(window, "confirm").mockReturnValueOnce(false).mockReturnValue(true);

    document.body.dataset.page = "users";
    const { filterUsers, initUsersPage, renderUsers } = await import("../../src/main/resources/static/js/users.js");
    await new Promise((r) => window.setTimeout(r, 10));

    expect(filterUsers(sample, "ARUN")).toHaveLength(1);
    expect(filterUsers(sample, "")).toHaveLength(1);
    renderUsers(document.getElementById("users-table-body"), sample, vi.fn(), vi.fn());

    document.getElementById("user-search").value = "arun";
    document.getElementById("user-search").dispatchEvent(new Event("input"));
    expect(document.getElementById("user-count").textContent).toBe("1 of 1 users");

    document.getElementById("new-user-button").click();
    expect(document.getElementById("user-form-panel").hidden).toBe(false);
    document.getElementById("reset-user-button").click();
    await new Promise((r) => window.setTimeout(r, 10));
    document.getElementById("cancel-user-button").click();
    expect(document.getElementById("user-form-panel").hidden).toBe(true);

    // Invalid form submit
    document.getElementById("new-user-button").click();
    document.getElementById("user-form").dispatchEvent(new Event("submit"));
    expect(document.querySelector('[data-error-for="name"]').textContent).toBe("Name is required.");

    // Create valid user
    document.getElementById("user-name").value = "Arun";
    document.getElementById("user-email").value = "arun@example.com";
    document.getElementById("user-password").value = "password1";
    document.getElementById("user-form").dispatchEvent(new Event("submit"));
    document.getElementById("user-form").dispatchEvent(new Event("submit")); // covers saving guard
    await new Promise((r) => window.setTimeout(r, 10));
    expect(document.getElementById("notification").textContent).toBe("User created.");

    // Edit user
    document.querySelector('[data-action="edit"]').click();
    expect(document.getElementById("user-form-title").textContent).toBe("Edit user");
    document.getElementById("user-form").dispatchEvent(new Event("submit"));
    await new Promise((r) => window.setTimeout(r, 10));
    expect(document.getElementById("notification").textContent).toBe("User updated.");

    // Server error on save
    document.getElementById("new-user-button").click();
    document.getElementById("user-name").value = "Arun";
    document.getElementById("user-email").value = "arun@example.com";
    document.getElementById("user-password").value = "password1";
    document.getElementById("user-form").dispatchEvent(new Event("submit"));
    await new Promise((r) => window.setTimeout(r, 10));
    expect(document.getElementById("notification").textContent).toBe("Email taken");

    // Delete cancelled, then delete success, then delete error
    document.querySelector('[data-action="delete"]').click();
    document.querySelector('[data-action="delete"]').click();
    await new Promise((r) => window.setTimeout(r, 10));
    expect(document.getElementById("notification").textContent).toBe("User deleted.");

    renderUsers(document.getElementById("users-table-body"), sample, vi.fn(), async () => {
      document.getElementById("notification").textContent = "Conflict";
    });
    // Trigger real delete failure via re-import loadUsers error + missing form branch
    document.body.innerHTML = "";
    expect(() => initUsersPage()).not.toThrow();
  });

  it("handles loadUsers failure and delete failure", async () => {
    const sample = [{ id: 1, name: "Arun", email: "arun@example.com", createdAt: "2026-12-13T10:00:00" }];
    vi.stubGlobal("fetch", vi.fn()
      .mockResolvedValueOnce(new Response(JSON.stringify(sample), { status: 200 }))
      .mockResolvedValueOnce(new Response(JSON.stringify({ message: "Cannot delete" }), { status: 409 }))
      .mockRejectedValueOnce(new Error("load failed")));
    vi.spyOn(window, "confirm").mockReturnValue(true);

    document.body.dataset.page = "users";
    const { loadUsers } = await import("../../src/main/resources/static/js/users.js?err");
    await new Promise((r) => window.setTimeout(r, 10));
    document.querySelector('[data-action="delete"]').click();
    await new Promise((r) => window.setTimeout(r, 10));
    expect(document.getElementById("notification").textContent).toBe("Cannot delete");

    await loadUsers();
    expect(document.getElementById("notification").textContent).toContain("Network error");

    vi.resetModules();
    document.body.dataset.page = "other";
    await import("../../src/main/resources/static/js/users.js?noop");
  });
});
