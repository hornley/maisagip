const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const test = require("node:test");
const vm = require("node:vm");

class Element {
  constructor() {
    this.listeners = {};
    this.classList = { removed: [], remove: (name) => this.classList.removed.push(name) };
    this.disabled = false;
  }

  addEventListener(type, listener) {
    this.listeners[type] = listener;
  }
}

test("validation reveals and focuses the Overview tab with its results", async () => {
  const source = fs.readFileSync(path.join(__dirname, "..", "dataset.js"), "utf8");
  const start = source.indexOf('validateBtn.addEventListener("click", async () => {');
  const end = source.indexOf('annotationExportButton.addEventListener("click", async () => {', start);
  assert.notEqual(start, -1);
  assert.notEqual(end, -1);

  const validateBtn = new Element();
  const problemsWrap = new Element();
  const problemsTitle = { textContent: "" };
  const problemsIcon = { className: "" };
  const problemList = { innerHTML: "" };
  const sections = [];
  const context = {
    validateBtn,
    problemsWrap,
    problemsTitle,
    problemsIcon,
    problemList,
    apiFetch: async () => ({ ok: true }),
    expectOk: async () => ({ ok: false, problems: ["Missing label"] }),
    selectWorkspaceSection: (...args) => sections.push(args),
    showError: (message) => { throw new Error(message); },
  };
  vm.runInNewContext(source.slice(start, end), context);
  await validateBtn.listeners.click();

  assert.deepEqual(sections, [["overview", true]]);
  assert.equal(problemsTitle.textContent, "1 validation problem");
  assert.match(problemList.innerHTML, /Missing label/);
  assert.deepEqual(problemsWrap.classList.removed, ["hidden"]);
  assert.equal(validateBtn.disabled, false);
});
