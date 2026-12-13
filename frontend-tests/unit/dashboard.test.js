import { beforeEach, describe, expect, it, vi } from "vitest";
import { calculateStats, loadDashboard, renderRecentTasks, renderStats } from "../../src/main/resources/static/js/dashboard.js";

describe("dashboard", () => {
  beforeEach(() => {
    vi.restoreAllMocks();
    document.body.dataset.page = "";
    document.body.innerHTML = `
      <button id="logout-button" type="button">Sign out</button>
      <div id="notification"></div>
      <strong id="total-users"></strong><strong id="total-tasks"></strong>
      <strong id="pending-tasks"></strong><strong id="in-progress-tasks"></strong>
      <strong id="completed-tasks"></strong><strong id="overdue-tasks"></strong>
      <div id="recent-tasks"></div>
    `;
  });

  it("calculates live task statistics and renders stats and recent tasks", () => {
    const tasks = [
      { status: "PENDING", dueDate: "2026-12-12" },
      { status: "IN_PROGRESS", dueDate: "2026-12-13" },
      { status: "COMPLETED", dueDate: "2026-12-01" }
    ];
    expect(calculateStats([{ id: 1 }], tasks, new Date("2026-12-13T10:00:00"))).toEqual({
      users: 1, tasks: 3, pending: 1, inProgress: 1, completed: 1, overdue: 1
    });

    const node = document.getElementById("recent-tasks");
    renderRecentTasks(node, []);
    expect(node.textContent).toContain("No tasks");
    renderRecentTasks(node, [{ title: "<unsafe>", userName: "A", dueDate: null, status: "IN_PROGRESS", createdAt: "2026-12-13T10:00:00" }]);
    expect(node.textContent).toContain("<unsafe>");
    expect(node.querySelector("script")).toBeNull();

    renderStats({ users: 1, tasks: 2, pending: 3, inProgress: 4, completed: 5, overdue: 6 });
    expect(document.getElementById("total-users").textContent).toBe("1");
    document.getElementById("total-users").remove();
    expect(() => renderStats({ users: 1, tasks: 2, pending: 3, inProgress: 4, completed: 5, overdue: 6 })).not.toThrow();
  });

  it("loads dashboard data on success and handles errors", async () => {
    vi.stubGlobal("fetch", vi.fn()
      .mockResolvedValueOnce(new Response(JSON.stringify([{ id: 1 }]), { status: 200 }))
      .mockResolvedValueOnce(new Response(JSON.stringify([{ title: "Task 1", userName: "A", status: "PENDING", dueDate: null, createdAt: "2026-12-13T10:00:00" }]), { status: 200 })));
    await loadDashboard();
    expect(document.getElementById("total-tasks").textContent).toBe("1");

    vi.resetModules();
    vi.stubGlobal("fetch", vi.fn().mockRejectedValue(new Error("offline")));
    document.body.dataset.page = "dashboard";
    await import("../../src/main/resources/static/js/dashboard.js");
    expect(document.getElementById("notification").textContent).toContain("Network error");
  });
});
