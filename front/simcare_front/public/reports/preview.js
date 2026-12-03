// Update only changed nodes: keep the iframe document and unchanged images alive.
window.updateReportPreview = function (frame, html) {
  const parsed = new window.DOMParser().parseFromString(html, "text/html");
  parsed.querySelectorAll("script").forEach((node) => node.remove());
  const doc = frame.contentDocument;
  if (!doc) return;
  if (!doc.head.querySelector("style"))
    doc.head.innerHTML = parsed.head.innerHTML;
  function patch(target, source) {
    if (target.nodeType === 3) {
      if (target.textContent !== source.textContent)
        target.textContent = source.textContent;
      return;
    }
    for (const attr of [...target.attributes])
      if (!source.hasAttribute(attr.name)) target.removeAttribute(attr.name);
    for (const attr of source.attributes)
      if (target.getAttribute(attr.name) !== attr.value)
        target.setAttribute(attr.name, attr.value);
    const nodes = [...source.childNodes];
    nodes.forEach((child, index) => {
      const existing = target.childNodes[index];
      if (!existing) target.appendChild(child.cloneNode(true));
      else if (
        existing.nodeType !== child.nodeType ||
        existing.nodeName !== child.nodeName
      )
        existing.replaceWith(child.cloneNode(true));
      else if (child.nodeType === 1 || child.nodeType === 3)
        patch(existing, child);
    });
    while (target.childNodes.length > nodes.length) target.lastChild.remove();
  }
  patch(doc.body, parsed.body);
};
