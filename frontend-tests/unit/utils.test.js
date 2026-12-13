import { beforeEach, describe, expect, it, vi } from "vitest";
import {
  bindLogoutButton,
  byNewest,
  clearNotification,
  formatDate,
  formatDateTime,
  isOverdue,
  makeElement,
  showNotification
} from "../../src/main/resources/static/js/utils.js";

describe("utilities", () => {
  beforeEach(() => {
    document.body.innerHTML = '<div id="root"></div>';
  });

  it("formats dates and gracefully handles empty or invalid values", () => {
    expect(formatDate(null)).toBe("—");
    expect(formatDate("not-a-date")).toBe("not-a-date");
    expect(formatDate("2026-12-13")).toContain("Dec");
    expect(formatDateTime(null)).toBe("—");
    expect(formatDateTime("not-a-date")).toBe("not-a-date");
    expect(formatDateTime("2026-12-13T10:00:00")).toContain("2026");
  });

  it("identifies overdue active tasks", () => {
    const today = new Date("2026-12-13T12:00:00");
    expect(isOverdue({ dueDate: "2026-12-12", status: "PENDING" }, today)).toBe(true);
    expect(isOverdue({ dueDate: "2026-12-12", status: "COMPLETED" }, today)).toBe(false);
    expect(isOverdue({ dueDate: null, status: "PENDING" }, today)).toBe(false);
    expect(isOverdue(null)).toBe(false);
  });

  it("sorts by newest and creates safe text nodes", () => {
    const newest = { createdAt: "2026-12-13T10:00:00" };
    const oldest = { createdAt: "2026-12-12T10:00:00" };
    expect(byNewest(newest, oldest)).toBeLessThan(0);
    expect(byNewest({}, {})).toBe(0);
    const element = makeElement("span", "<script>bad</script>", "safe");
    expect(element.textContent).toContain("<script>");
    expect(element.className).toBe("safe");
    const empty = makeElement("div");
    expect(empty.textContent).toBe("");
  });

  it("shows and clears notifications", () => {
    const node = document.createElement("div");
    showNotification(node, "Done");
    expect(node.textContent).toBe("Done");
    expect(node.className).toContain("success");
    showNotification(node, "No", "error");
    expect(node.className).toContain("error");
    clearNotification(node);
    expect(node.textContent).toBe("");
    expect(() => showNotification(null, "x")).not.toThrow();
    expect(() => clearNotification(null)).not.toThrow();
  });

  it("binds logout button and handles success or failure", async () => {
    bindLogoutButton(null, {});
    const button = document.createElement("button");
    const assignSpy = vi.fn();
    vi.stubGlobal("location", { assign: assignSpy });
    const apiClient = { post: vi.fn().mockResolvedValueOnce(null).mockRejectedValueOnce(new Error("fail")) };
    bindLogoutButton(button, apiClient);

    button.click();
    await new Promise((r) => window.setTimeout(r, 0));
    expect(apiClient.post).toHaveBeenCalledWith("/api/auth/logout", {});
    expect(assignSpy).toHaveBeenCalledWith("/login.html");

    button.click();
    await new Promise((r) => window.setTimeout(r, 0));
    expect(assignSpy).toHaveBeenCalledTimes(2);
    vi.unstubAllGlobals();
  });
});
