import { onMounted, onUnmounted } from "vue";
import { currentUser } from "../../shared/api/auth-api";
import { emptyReport } from "./report-api";

export function useReportWindows(draft, error, notice) {
  const windows = new Map();
  const origin = window.location.origin;
  function openReport(sceneIndex, reportIndex, kind, mode = "edit") {
    error.value = "";
    const scene = draft.value.scenes[sceneIndex];
    const report = reportIndex == null ? null : scene.reports?.[reportIndex];
    if (!report && (scene.reports?.length || 0) >= 30) {
      error.value = "每个场景最多30份报告";
      return;
    }
    const channel = window.crypto.randomUUID();
    const exam = window.location.pathname.match(
      /^\/student\/(exams|practices)\/(\d+)\//,
    );
    const child = window.open(
      `${exam ? `/student/${exam[1]}/${exam[2]}/reports` : "/teacher/reports"}/${kind}?channel=${channel}&mode=${mode}`,
      "_blank",
    );
    if (!child) {
      error.value = "请允许浏览器打开新页面后重试";
      return;
    }
    windows.set(channel, {
      child,
      scene,
      report,
      kind,
      mode,
      base: JSON.stringify(report),
      user: currentUser.value?.id,
    });
  }
  function receive(event) {
    const { type, channel, report } = event.data || {};
    const entry = windows.get(channel);
    if (event.origin !== origin || !entry || entry.child !== event.source)
      return;
    const send = (data) =>
      entry.child.postMessage({ channel, ...data }, origin);
    if (
      entry.user !== currentUser.value?.id ||
      !draft.value.scenes.includes(entry.scene)
    ) {
      send({
        type: "REPORT_ERROR",
        message: "账号或场景已改变，请关闭页面重新打开",
      });
      return;
    }
    if (type === "REPORT_WINDOW_READY")
      send({
        type: "REPORT_WINDOW_DATA",
        report: JSON.parse(
          JSON.stringify(entry.report || emptyReport(entry.kind)),
        ),
        patient: JSON.parse(JSON.stringify(draft.value.patient)),
        caseInfo: {
          diagnosis: draft.value.info.diagnosis || "",
          keywords: draft.value.info.keywords || "",
        },
        scene: entry.scene.name,
      });
    if (type === "REPORT_WINDOW_SAVE" && entry.mode === "edit") {
      if (
        report?.kind !== entry.kind ||
        JSON.stringify(entry.report) !== entry.base ||
        (entry.report && !entry.scene.reports?.includes(entry.report))
      ) {
        send({
          type: "REPORT_ERROR",
          message: "报告已被其他窗口修改或移除，请重新打开",
        });
        return;
      }
      const reports = (entry.scene.reports ||= []);
      if (entry.report)
        reports.splice(reports.indexOf(entry.report), 1, report);
      else if (reports.length < 30) reports.push(report);
      else {
        send({ type: "REPORT_ERROR", message: "当前场景报告已达30份" });
        return;
      }
      notice.value = "报告已加入当前场景，请保存案例以写入数据库";
      send({ type: "REPORT_SAVED" });
      windows.delete(channel);
    }
  }
  function hasOpenEditors() {
    return [...windows.values()].some(
      (entry) => entry.mode === "edit" && !entry.child.closed,
    );
  }
  onMounted(() => window.addEventListener("message", receive));
  onUnmounted(() => window.removeEventListener("message", receive));
  return { openReport, hasOpenEditors };
}
