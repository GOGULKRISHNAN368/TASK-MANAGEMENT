import { beforeEach, describe, expect, it, vi } from "vitest";

const loginHtml = `
  <h1 id="auth-heading">Sign in</h1>
  <button id="tab-login" type="button"></button>
  <button id="tab-register" type="button"></button>
  <div id="notification"></div>
  <form id="login-form">
    <input id="login-email"><input id="login-password">
    <span data-error-for="email"></span><span data-error-for="password"></span>
    <button id="login-button" type="submit">Sign in</button>
  </form>
  <form id="register-form" hidden>
    <input id="register-name"><input id="register-email"><input id="register-password">
    <span data-error-for="name"></span><span data-error-for="email"></span><span data-error-for="password"></span>
    <button id="register-button" type="submit">Create account</button>
  </form>
`;

describe("login page", () => {
  beforeEach(() => {
    vi.resetModules();
    vi.restoreAllMocks();
    document.body.dataset.page = "";
    document.body.innerHTML = loginHtml;
  });

  it("switches tabs and handles valid and invalid login and registration", async () => {
    const { handleLogin, handleRegister, initLoginPage, switchAuthMode } =
      await import("../../src/main/resources/static/js/login.js");

    initLoginPage();
    document.getElementById("tab-register").click();
    expect(document.getElementById("register-form").hidden).toBe(false);
    expect(document.getElementById("auth-heading").textContent).toBe("Create account");
    document.getElementById("tab-login").click();
    expect(document.getElementById("login-form").hidden).toBe(false);
    switchAuthMode("register");

    const navigate = vi.fn();
    await handleLogin({ preventDefault: vi.fn(), currentTarget: document.getElementById("login-form") }, navigate);
    expect(document.querySelector('#login-form [data-error-for="email"]').textContent).toBe("Email is required.");

    document.getElementById("login-email").value = "arun@example.com";
    document.getElementById("login-password").value = "password1";
    document.cookie = "XSRF-TOKEN=tok; path=/";
    vi.stubGlobal("fetch", vi.fn()
      .mockResolvedValueOnce(new Response(JSON.stringify({ id: 1 }), { status: 200 }))
      .mockResolvedValueOnce(new Response(JSON.stringify({ message: "Invalid email or password" }), { status: 401 })));

    const assignSpy = vi.fn();
    vi.stubGlobal("location", { assign: assignSpy });
    await handleLogin({ preventDefault: vi.fn(), currentTarget: document.getElementById("login-form") });
    expect(assignSpy).toHaveBeenCalledWith("/");

    await handleLogin({ preventDefault: vi.fn(), currentTarget: document.getElementById("login-form") });
    expect(document.getElementById("notification").textContent).toContain("Invalid email or password");

    await handleRegister({ preventDefault: vi.fn(), currentTarget: document.getElementById("register-form") });
    expect(document.querySelector('#register-form [data-error-for="name"]').textContent).toBe("Name is required.");

    document.getElementById("register-name").value = "Maya";
    document.getElementById("register-email").value = "maya@example.com";
    document.getElementById("register-password").value = "password1";
    vi.stubGlobal("fetch", vi.fn()
      .mockResolvedValueOnce(new Response(JSON.stringify({ id: 2 }), { status: 201 }))
      .mockResolvedValueOnce(new Response(JSON.stringify({ id: 2 }), { status: 200 }))
      .mockResolvedValueOnce(new Response(JSON.stringify({ message: "Email exists", fieldErrors: { email: "Taken" } }), { status: 409 })));

    await handleRegister({ preventDefault: vi.fn(), currentTarget: document.getElementById("register-form") });
    expect(assignSpy).toHaveBeenCalledTimes(2);

    await handleRegister({ preventDefault: vi.fn(), currentTarget: document.getElementById("register-form") });
    expect(document.querySelector('#register-form [data-error-for="email"]').textContent).toBe("Taken");
    vi.unstubAllGlobals();
  });

  it("auto-initializes when page is login and skips when forms are absent", async () => {
    document.body.innerHTML = "";
    const mod = await import("../../src/main/resources/static/js/login.js");
    expect(() => mod.initLoginPage()).not.toThrow();

    vi.resetModules();
    document.body.dataset.page = "login";
    document.body.innerHTML = loginHtml;
    await import("../../src/main/resources/static/js/login.js");
    document.getElementById("tab-register").click();
    expect(document.getElementById("register-form").hidden).toBe(false);
  });
});
