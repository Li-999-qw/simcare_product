/* global data, drawRows, update, reportReadonly */
/* Runs only inside report_item.html. Authentication stays in the parent Vue page. */
(() => {
  const button = document.createElement("button");
  button.id = "aiGenerate";
  button.type = "button";
  button.hidden = reportReadonly;
  button.textContent = "✦ AI 生成";
  document.getElementById("excelImport").after(button);
  const dialog = document.createElement("dialog");
  dialog.className = "lab-ai-dialog";
  dialog.setAttribute("aria-labelledby", "lab-ai-title");
  dialog.innerHTML = `<form id="lab-ai-form"><header><h2 id="lab-ai-title">AI 生成检验项目</h2><button type="button" id="lab-ai-close" aria-label="关闭">×</button></header><label for="lab-ai-description">描述需要生成的检验</label><textarea id="lab-ai-description" maxlength="2000" rows="5" required placeholder="例如：为成年男性肺炎教学案例生成血常规，体现白细胞和中性粒细胞升高，包含结果、单位及参考区间。"></textarea><p class="lab-ai-hint">AI 生成结果具有不确定性，请核对检验项目、数值及参考区间。</p><p id="lab-ai-error" role="alert" hidden></p><p id="lab-ai-progress" role="status" hidden>正在生成检验项目，请稍候…</p><footer><button type="button" id="lab-ai-cancel">取消</button><button type="submit" id="lab-ai-submit">生成并添加</button></footer></form>`;
  document.body.append(dialog);
  const prompt = document.getElementById("lab-ai-description");
  const error = document.getElementById("lab-ai-error");
  const submit = document.getElementById("lab-ai-submit");
  let requestId = null;
  function busy(value) {
    submit.disabled = value;
    prompt.disabled = value;
    document.getElementById("lab-ai-progress").hidden = !value;
    if (value)
      document.getElementById("lab-ai-progress").textContent =
        "正在生成检验项目，请稍候…";
    submit.textContent = value ? "生成中…" : "生成并添加";
  }
  function fail(message) {
    error.textContent = message;
    error.hidden = false;
  }
  function close() {
    if (requestId)
      window.parent.postMessage(
        { type: "LAB_AI_CANCEL" },
        window.location.origin,
      );
    requestId = null;
    busy(false);
    dialog.close();
  }
  button.onclick = () => {
    error.hidden = true;
    dialog.showModal();
    prompt.focus();
  };
  document.getElementById("lab-ai-cancel").onclick = close;
  document.getElementById("lab-ai-close").onclick = close;
  dialog.addEventListener("cancel", (event) => {
    event.preventDefault();
    close();
  });
  document.getElementById("lab-ai-form").onsubmit = (event) => {
    event.preventDefault();
    if (requestId || reportReadonly) return;
    const description = prompt.value.trim();
    if (!description) return fail("请描述需要生成的检验项目。");
    if (window.parent === window)
      return fail("请从案例编辑页面打开检验报告后使用 AI 生成。");
    if (data.rows.length >= 500)
      return fail("最多支持500个检验项目，请先移除部分项目。");
    error.hidden = true;
    requestId = window.crypto.randomUUID();
    busy(true);
    window.parent.postMessage(
      {
        type: "LAB_AI_GENERATE",
        requestId,
        description,
        reportName: data.title || "",
      },
      window.location.origin,
    );
  };
  window.addEventListener("message", (event) => {
    if (
      event.origin !== window.location.origin ||
      event.source !== window.parent
    )
      return;
    const message = event.data || {};
    if (message.type === "REPORT_INIT") {
      button.hidden = !!message.readonly;
      return;
    }
    if (
      message.type !== "LAB_AI_RESULT" ||
      !requestId ||
      message.requestId !== requestId
    )
      return;
    requestId = null;
    busy(false);
    if (message.error) return fail(message.error);
    const fields = {
      name: 200,
      code: 64,
      result: 500,
      unit: 64,
      reference: 200,
    };
    if (
      !Array.isArray(message.rows) ||
      !message.rows.length ||
      message.rows.length > 50 ||
      message.rows.some(
        (row) =>
          !row ||
          Object.entries(fields).some(
            ([key, max]) =>
              typeof row[key] !== "string" || row[key].length > max,
          ) ||
          !row.name.trim() ||
          !row.result.trim(),
      )
    )
      return fail("生成结果格式不正确，请调整描述后重试。原有项目未修改。");
    const names = new Set(
      data.rows.map((row) => row.name.trim().toLowerCase()),
    );
    const additions = [];
    for (const row of message.rows) {
      const name = row.name.trim().toLowerCase();
      if (names.has(name)) continue;
      names.add(name);
      additions.push(
        Object.fromEntries(
          Object.keys(fields).map((key) => [key, row[key].trim()]),
        ),
      );
    }
    if (!additions.length)
      return fail("生成的项目已在表格中，未重复添加，请调整描述。");
    if (data.rows.length + additions.length > 500)
      return fail("添加后将超过500项限制，请减少生成项目或清理表格后重试。");
    data.rows.push(...additions);
    drawRows();
    update();
    document.getElementById("status").textContent =
      `AI 已添加 ${additions.length} 项，跳过 ${message.rows.length - additions.length} 个同名项目。请核对模拟结果后保存。`;
    dialog.close();
  });
})();
