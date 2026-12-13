import { beforeEach, describe, expect, it, vi } from "vitest";

const tasksHtml = `
  <button id="logout-button" type="button">Sign out</button>
  <button id="new-task-button" type="button">Create task</button>
  <div id="notification"></div>
  <section id="task-form-panel" hidden>
    <h2 id="task-form-title">Create task</h2>
    <button id="cancel-task-button" type="button">×</button>
    <form id="task-form">
      <input id="task-id" type="hidden">
      <input id="task-title"><span data-error-for="title"></span>
      <textarea id="task-description"></textarea><span data-error-for="description"></span>
      <select id="task-status"><option value="PENDING">Pending</option><option value="IN_PROGRESS">In progress</option><option value="COMPLETED">Completed</option></select><span data-error-for="status"></span>
      <select id="task-priority"><option value="LOW">Low</option><option value="MEDIUM">Medium</option><option value="HIGH">High</option></select><span data-error-for="priority"></span>
      <input id="task-due-date" type="date"><span data-error-for="dueDate"></span>
      <select id="task-user-id"><option value="">Select</option></select><span data-error-for="userId"></span>
      <button id="save-task-button" type="submit">Save task</button>
      <button id="reset-task-button" type="reset">Reset</button>
    </form>
  </section>
  <input id="task-search">
  <select id="status-filter"><option value="">All</option><option value="PENDING">Pending</option></select>
  <select id="priority-filter"><option value="">All</option><option value="HIGH">High</option></select>
  <select id="user-filter"><option value="">All</option></select>
  <input id="due-date-filter" type="date">
  <button id="clear-filters" type="button">Clear</button>
  <table><tbody id="tasks-table-body"></tbody></table>
  <div id="tasks-empty" hidden></div>
`;

describe("tasks UI", () => {
  beforeEach(() => {
    vi.resetModules();
    vi.restoreAllMocks();
    document.body.dataset.page = "";
    document.body.innerHTML = tasksHtml;
    document.cookie = "XSRF-TOKEN=tok; path=/";
  });

  it("covers filtering, rendering, create, edit, inline status/priority, delete, and errors", async () => {
    const users = [{ id: 1, name: "Arun", email: "arun@example.com" }];
    const tasks = [{ id: 1, title: "<task>", description: "desc", userId: 1, userName: "Arun", status: "PENDING", priority: "HIGH", dueDate: "2026-12-20" }];
    const noDescTask = [{ id: 2, title: "Plain", description: null, userId: 1, userName: "Arun", status: "PENDING", priority: "LOW", dueDate: null }];

    vi.stubGlobal("fetch", vi.fn()
      .mockResolvedValueOnce(new Response(JSON.stringify(users), { status: 200 })) // users
      .mockResolvedValueOnce(new Response(JSON.stringify(tasks), { status: 200 })) // tasks
      .mockResolvedValueOnce(new Response(JSON.stringify(tasks[0]), { status: 201 })) // create
      .mockResolvedValueOnce(new Response(JSON.stringify(tasks), { status: 200 })) // reload
      .mockResolvedValueOnce(new Response(JSON.stringify(noDescTask[0]), { status: 200 })) // update
      .mockResolvedValueOnce(new Response(JSON.stringify(noDescTask), { status: 200 })) // reload
      .mockResolvedValueOnce(new Response(JSON.stringify({ message: "Bad task", fieldErrors: { title: "Bad" } }), { status: 400 })) // create fail
      .mockResolvedValueOnce(new Response(JSON.stringify(noDescTask[0]), { status: 200 })) // patch status ok
      .mockResolvedValueOnce(new Response(JSON.stringify(noDescTask), { status: 200 })) // reload
      .mockResolvedValueOnce(new Response(JSON.stringify({ message: "Status fail" }), { status: 400 })) // patch status fail
      .mockResolvedValueOnce(new Response(JSON.stringify(noDescTask[0]), { status: 200 })) // patch priority ok
      .mockResolvedValueOnce(new Response(JSON.stringify(noDescTask), { status: 200 })) // reload
      .mockResolvedValueOnce(new Response(JSON.stringify({ message: "Priority fail" }), { status: 400 })) // patch priority fail
      .mockResolvedValueOnce(new Response(null, { status: 204 })) // delete ok
      .mockResolvedValueOnce(new Response(JSON.stringify([]), { status: 200 })) // reload
      .mockResolvedValueOnce(new Response(JSON.stringify([]), { status: 200 })) // clear filters reload
      .mockResolvedValueOnce(new Response(JSON.stringify({ message: "Delete fail" }), { status: 404 })) // delete fail
      .mockRejectedValueOnce(new Error("tasks load fail")));

    vi.spyOn(window, "confirm").mockReturnValueOnce(false).mockReturnValue(true);
    document.body.dataset.page = "tasks";
    const { buildTaskQuery, initTasksPage, loadTasks, renderTasks } = await import("../../src/main/resources/static/js/tasks.js");
    await new Promise((r) => window.setTimeout(r, 15));

    expect(buildTaskQuery({ search: "unit test", status: "PENDING", priority: "", userId: "", dueDate: "" })).toBe("?search=unit+test&status=PENDING");
    expect(buildTaskQuery({ search: "", status: "" })).toBe("");

    document.getElementById("new-task-button").click();
    document.getElementById("reset-task-button").click();
    await new Promise((r) => window.setTimeout(r, 10));
    document.getElementById("cancel-task-button").click();

    // Validation error
    document.getElementById("new-task-button").click();
    document.getElementById("task-form").dispatchEvent(new Event("submit"));
    expect(document.querySelector('[data-error-for="title"]').textContent).toBe("Title is required.");

    // Create task
    document.getElementById("task-title").value = "Test";
    document.getElementById("task-description").value = "desc";
    document.getElementById("task-status").value = "PENDING";
    document.getElementById("task-priority").value = "HIGH";
    document.getElementById("task-due-date").value = "2026-12-20";
    document.getElementById("task-user-id").value = "1";
    document.getElementById("task-form").dispatchEvent(new Event("submit"));
    document.getElementById("task-form").dispatchEvent(new Event("submit")); // covers saving guard
    await new Promise((r) => window.setTimeout(r, 15));
    expect(document.getElementById("notification").textContent).toBe("Task created.");

    // Edit task with description/dueDate, then edit task with null description/dueDate
    document.querySelector(".button.secondary.small").click();
    expect(document.getElementById("task-form-title").textContent).toBe("Edit task");
    document.getElementById("task-form").dispatchEvent(new Event("submit"));
    await new Promise((r) => window.setTimeout(r, 15));
    expect(document.getElementById("notification").textContent).toBe("Task updated.");
    document.querySelector(".button.secondary.small").click();
    expect(document.getElementById("task-description").value).toBe("");
    document.getElementById("cancel-task-button").click();

    // Create error
    document.getElementById("new-task-button").click();
    document.getElementById("task-title").value = "Test";
    document.getElementById("task-user-id").value = "1";
    document.getElementById("task-form").dispatchEvent(new Event("submit"));
    await new Promise((r) => window.setTimeout(r, 15));
    expect(document.getElementById("notification").textContent).toBe("Bad task");

    // Status change ok & fail
    const statusSelect = document.querySelector(".status-control");
    statusSelect.value = "COMPLETED";
    statusSelect.dispatchEvent(new Event("change"));
    await new Promise((r) => window.setTimeout(r, 15));
    expect(document.getElementById("notification").textContent).toBe("Task status updated.");

    const statusSelect2 = document.querySelector(".status-control");
    statusSelect2.value = "IN_PROGRESS";
    statusSelect2.dispatchEvent(new Event("change"));
    await new Promise((r) => window.setTimeout(r, 15));
    expect(document.getElementById("notification").textContent).toBe("Status fail");

    // Priority change ok & fail
    const prioritySelect = document.querySelector(".priority-control");
    prioritySelect.value = "HIGH";
    prioritySelect.dispatchEvent(new Event("change"));
    await new Promise((r) => window.setTimeout(r, 15));
    expect(document.getElementById("notification").textContent).toBe("Task priority updated.");

    const prioritySelect2 = document.querySelector(".priority-control");
    prioritySelect2.value = "MEDIUM";
    prioritySelect2.dispatchEvent(new Event("change"));
    await new Promise((r) => window.setTimeout(r, 15));
    expect(document.getElementById("notification").textContent).toBe("Priority fail");

    // Delete cancel then delete ok
    document.querySelector(".button.danger.small").click();
    document.querySelector(".button.danger.small").click();
    await new Promise((r) => window.setTimeout(r, 15));
    expect(document.getElementById("notification").textContent).toBe("Task deleted.");

    // Clear filters
    document.getElementById("clear-filters").click();
    await new Promise((r) => window.setTimeout(r, 15));

    // Render with callback + delete fail + loadTasks fail
    renderTasks(document.getElementById("tasks-table-body"), noDescTask, vi.fn(), async () => {}, vi.fn(), vi.fn());
    const editFn = vi.fn();
    const removeFn = vi.fn();
    renderTasks(document.getElementById("tasks-table-body"), tasks, editFn, removeFn, vi.fn(), vi.fn());
    document.querySelector(".button.secondary.small").click();
    expect(editFn).toHaveBeenCalled();

    // Missing form guard
    document.body.innerHTML = "";
    await expect(initTasksPage()).resolves.toBeUndefined();
    await loadTasks().catch(() => {});
  });

  it("handles init load failure and delete failure", async () => {
    const users = [{ id: 1, name: "Arun", email: "arun@example.com" }];
    const tasks = [{ id: 1, title: "Task", description: null, userId: 1, userName: "Arun", status: "PENDING", priority: "LOW", dueDate: null }];

    vi.stubGlobal("fetch", vi.fn()
      .mockResolvedValueOnce(new Response(JSON.stringify(users), { status: 200 }))
      .mockResolvedValueOnce(new Response(JSON.stringify(tasks), { status: 200 }))
      .mockResolvedValueOnce(new Response(JSON.stringify({ message: "Delete failed" }), { status: 404 }))
      .mockRejectedValueOnce(new Error("tasks down")));
    vi.spyOn(window, "confirm").mockReturnValue(true);

    document.body.dataset.page = "tasks";
    const { initTasksPage, loadTasks } = await import("../../src/main/resources/static/js/tasks.js?delerr");
    await new Promise((r) => window.setTimeout(r, 15));
    document.querySelector(".button.danger.small").click();
    await new Promise((r) => window.setTimeout(r, 15));
    expect(document.getElementById("notification").textContent).toBe("Delete failed");

    await loadTasks();
    expect(document.getElementById("notification").textContent).toContain("Network error");

    vi.stubGlobal("fetch", vi.fn().mockRejectedValueOnce(new Error("users down")));
    await initTasksPage();
    expect(document.getElementById("notification").textContent).toContain("Network error");

    vi.resetModules();
    document.body.dataset.page = "other";
    await import("../../src/main/resources/static/js/tasks.js?noop");
  });
});
