window.API = (() => {
  async function request(path, options = {}) {
    const res = await fetch(path, {
      headers: { 'Content-Type': 'application/json', ...(options.headers || {}) },
      ...options
    });
    const text = await res.text();
    let data = null;
    try { data = text ? JSON.parse(text) : null; } catch { data = text; }
    if (!res.ok) {
      const msg = (data && data.error) ? data.error : `خطأ HTTP ${res.status}`;
      throw new Error(msg);
    }
    return data;
  }

  function qs(params = {}) {
    const u = new URLSearchParams();
    Object.entries(params).forEach(([k, v]) => {
      if (v !== undefined && v !== null && String(v).trim() !== '') u.set(k, v);
    });
    const s = u.toString();
    return s ? `?${s}` : '';
  }

  return {
    health: async () => {
      try {
        const ctrl = new AbortController();
        const t = setTimeout(() => ctrl.abort(), 1200);
        const res = await fetch('/api/health', { signal: ctrl.signal });
        clearTimeout(t);
        if (!res.ok) return false;
        const d = await res.json();
        return !!(d && d.ok);
      } catch {
        return false;
      }
    },
    lanInfo: async () => {
      try {
        const ctrl = new AbortController();
        const t = setTimeout(() => ctrl.abort(), 1200);
        const res = await fetch('/api/lan-info', { signal: ctrl.signal });
        clearTimeout(t);
        if (!res.ok) return null;
        const d = await res.json();
        return d && d.ok ? d : null;
      } catch {
        return null;
      }
    },
    importZip: async (file) => {
      const buf = await file.arrayBuffer();
      const res = await fetch('/api/import/zip', {
        method: 'POST',
        headers: { 'Content-Type': 'application/zip' },
        body: buf
      });
      const data = await res.json().catch(() => ({}));
      if (!res.ok) throw new Error(data.error || `خطأ HTTP ${res.status}`);
      return data;
    },
    bootstrap: () => request('/api/bootstrap'),
    saveConfig: (cfg) => request('/api/config', { method: 'PUT', body: JSON.stringify(cfg) }),
    listAudits: (filters) => request('/api/audits' + qs(filters)),
    summary: (filters) => request('/api/audits/summary' + qs(filters)),
    exportUrl: (filters) => '/api/audits/export.csv' + qs(filters),
    createAudit: (payload) => request('/api/audits', { method: 'POST', body: JSON.stringify(payload) }),
    updateAudit: (id, payload) => request(`/api/audits/${encodeURIComponent(id)}`, { method: 'PUT', body: JSON.stringify(payload) }),
    deleteAudit: (id) => request(`/api/audits/${encodeURIComponent(id)}`, { method: 'DELETE' }),
    uploadInvoice: (fileName, dataUrl) => request('/api/invoices/upload', {
      method: 'POST',
      body: JSON.stringify({ fileName, dataUrl })
    }),
    saveMaster: (type, item) => {
      const isEdit = !!item.id;
      const url = isEdit ? `/api/master/${type}/${encodeURIComponent(item.id)}` : `/api/master/${type}`;
      return request(url, { method: isEdit ? 'PUT' : 'POST', body: JSON.stringify(item) });
    },
    deleteMaster: (type, id) => request(`/api/master/${type}/${encodeURIComponent(id)}`, { method: 'DELETE' })
  };
})();
