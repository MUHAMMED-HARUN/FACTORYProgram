(() => {
  const state = {
    backendOnline: false,
    lanInfo: null,
    config: {},
    supervisors: [],
    products: [],
    warehouses: [],
    shifts: [],
    audits: [],
    pendingAudits: [],
    summary: null,
    draftDispatches: [],
    masterCtx: null
  };

  const $ = (id) => document.getElementById(id);
  const numFmt = new Intl.NumberFormat('ar', { numberingSystem: 'latn' });
  const fmtNum = (n) => numFmt.format(Number(n || 0));

  function toast(msg, kind = 'success') {
    const el = $('toast');
    el.textContent = msg;
    el.className = `toast ${kind}`;
    clearTimeout(toast._t);
    toast._t = setTimeout(() => el.classList.add('hidden'), 3600);
  }

  function esc(s) {
    return String(s ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
  }

  function applyTheme(cfg) {
    $('appTitle').textContent = cfg.appName || 'نظام مراقبة إنتاج المصنع';
    $('appSubtitle').textContent = cfg.subtitle || '';
    document.title = cfg.appName || 'نظام مراقبة إنتاج المصنع';
    const t = cfg.theme || {};
    const map = {
      background: '--bg', surface: '--surface', text: '--text', mutedText: '--muted',
      border: '--border', primary: '--primary', primaryHover: '--primary-hover',
      primarySoft: '--primary-soft', accent: '--accent', accentSoft: '--accent-soft',
      success: '--success', danger: '--danger'
    };
    Object.entries(map).forEach(([k, cssVar]) => {
      if (t[k]) document.documentElement.style.setProperty(cssVar, t[k]);
    });
  }

  function fillSelect(el, items, { emptyLabel = null, labelFn = (x) => x.name, valueFn = (x) => x.id } = {}) {
    const prev = el.value;
    el.innerHTML = '';
    if (emptyLabel !== null) el.insertAdjacentHTML('beforeend', `<option value="">${esc(emptyLabel)}</option>`);
    items.forEach((it) => {
      el.insertAdjacentHTML('beforeend', `<option value="${esc(valueFn(it))}">${esc(labelFn(it))}</option>`);
    });
    if (prev) el.value = prev;
  }

  function currentFilters() {
    return {
      q: $('fQuery').value,
      dateFrom: $('fDateFrom').value,
      dateTo: $('fDateTo').value,
      supervisorId: $('fSupervisor').value,
      productId: $('fProduct').value,
      warehouseId: $('fWarehouse').value,
      shiftId: $('fShift').value,
      hasDispatch: $('fDispatch').value
    };
  }

  function populateDropdowns() {
    const prodLabel = (p) => `${p.code} — ${p.name}`;
    fillSelect($('fSupervisor'), state.supervisors, { emptyLabel: 'الكل' });
    fillSelect($('fProduct'), state.products, { emptyLabel: 'الكل', labelFn: prodLabel });
    fillSelect($('fWarehouse'), state.warehouses, { emptyLabel: 'الكل' });
    fillSelect($('fShift'), state.shifts, { emptyLabel: 'الكل' });

    fillSelect($('aSupervisor'), state.supervisors, { emptyLabel: 'اختر المشرف...' });
    fillSelect($('aProduct'), state.products, { emptyLabel: 'اختر الموديل...', labelFn: prodLabel });
    fillSelect($('aShift'), state.shifts, { emptyLabel: 'اختر فترة الدوام...' });
  }

  function renderKpis(sum) {
    if (!sum) return;
    $('kpiGrid').innerHTML = `
      <div class="kpi-card">
        <div class="kpi-label">السجلات المعتمدة</div>
        <div class="kpi-value">${fmtNum(sum.totalAudits)}</div>
      </div>
      <div class="kpi-card success">
        <div class="kpi-label">إجمالي الإنتاج</div>
        <div class="kpi-value">${fmtNum(sum.totalProduced)}</div>
      </div>
      <div class="kpi-card accent">
        <div class="kpi-label">المصدّر للمستودعات</div>
        <div class="kpi-value">${fmtNum(sum.totalDispatched)}</div>
      </div>
      <div class="kpi-card">
        <div class="kpi-label">المتبقي في المصنع</div>
        <div class="kpi-value">${fmtNum(sum.totalRemaining)}</div>
      </div>
      <div class="kpi-card accent">
        <div class="kpi-label">فواتير موثّقة بالصورة</div>
        <div class="kpi-value">${fmtNum(sum.invoicesCount)}</div>
      </div>
    `;
  }

  function invoiceSrc(obj) {
    if (!obj) return '';
    if (obj.invoiceImageDataUrl) return obj.invoiceImageDataUrl;
    if (obj.invoiceImagePath) return '/' + obj.invoiceImagePath.replace(/^\/+/, '');
    return '';
  }

  function openInvoicesViewer(rec) {
    const list = (Array.isArray(rec.dispatches) && rec.dispatches.length)
      ? rec.dispatches
      : [{ warehouseName: rec.warehouseName, qty: rec.dispatchedQty, invoiceNumber: rec.invoiceNumber, invoiceImageDataUrl: rec.invoiceImageDataUrl, invoiceImagePath: rec.invoiceImagePath }];
    $('imageModalTitle').textContent = `فواتير التصدير (${list.length}) — ${rec.productCode}`;
    $('imageModalBody').innerHTML = list.map((d, i) => {
      const src = invoiceSrc(d);
      return `
        <div class="dispatch-row invoice-viewer-item">
          <div class="dispatch-row-head">
            <span>فاتورة #${i + 1} ${d.invoiceNumber ? `(<bdi>${esc(d.invoiceNumber)}</bdi>)` : ''}</span>
            <span>${esc(d.warehouseName || '—')} • <strong class="num">${fmtNum(d.qty || 0)}</strong></span>
          </div>
          ${src ? `<img src="${esc(src)}" class="full-invoice-img" alt="صورة الفاتورة" />` : '<div class="invoice-viewer-empty">لا توجد صورة مرفقة لهذه الفاتورة</div>'}
        </div>`;
    }).join('');
    openModal('imageModal');
  }

  function renderAudits() {
    const body = $('auditsBody');
    const empty = $('auditsEmpty');
    const countBadge = $('auditsCountBadge');
    if (countBadge) countBadge.textContent = fmtNum(state.audits.length);
    if (!state.audits.length) {
      body.innerHTML = '';
      empty.classList.remove('hidden');
      return;
    }
    empty.classList.add('hidden');
    body.innerHTML = state.audits.map((a) => {
      const img = invoiceSrc(a);
      return `
      <tr>
        <td><strong class="num"><bdi>${esc(a.auditDate)}</bdi></strong><span class="cell-sub num"><bdi>${esc(a.auditTime)}</bdi></span></td>
        <td><span class="badge">${esc(a.shiftName)}</span></td>
        <td><bdi>${esc(a.supervisorName)}</bdi></td>
        <td><span class="badge badge-sku"><bdi>${esc(a.productCode)}</bdi></span> <bdi>${esc(a.productName)}</bdi></td>
        <td class="num-col"><strong>${fmtNum(a.producedQty)}</strong> ${esc(a.unit)}</td>
        <td>${a.hasDispatch ? `<span class="badge badge-ok">نعم</span> <bdi>${esc(a.warehouseName)}</bdi>` : '<span class="badge badge-no">لا</span>'}</td>
        <td class="num-col">${fmtNum(a.hasDispatch ? a.dispatchedQty : 0)}</td>
        <td class="num-col"><strong>${fmtNum(a.remainingQty)}</strong></td>
        <td>
          ${img
            ? `<button type="button" class="btn btn-accent btn-xs" data-view-img="${esc(a.id)}">عرض الصورة</button>`
            : (a.invoiceNumber ? `<bdi>${esc(a.invoiceNumber)}</bdi>` : '—')}
        </td>
        <td class="row-actions">
          <button type="button" class="btn btn-ghost btn-xs" data-edit="${esc(a.id)}">تعديل</button>
          <button type="button" class="btn btn-danger btn-xs" data-del="${esc(a.id)}">حذف</button>
        </td>
      </tr>`;
    }).join('');

    body.querySelectorAll('[data-view-img]').forEach((btn) => {
      btn.addEventListener('click', () => {
        const rec = state.audits.find((x) => x.id === btn.dataset.viewImg);
        if (rec) openInvoicesViewer(rec);
      });
    });
    body.querySelectorAll('[data-edit]').forEach((btn) => {
      btn.addEventListener('click', () => {
        const rec = state.audits.find((x) => x.id === btn.dataset.edit);
        if (rec) openAuditModal(rec);
      });
    });
    body.querySelectorAll('[data-del]').forEach((btn) => {
      btn.addEventListener('click', async () => {
        if (!confirm('هل تريد حذف هذا السجل من ملفات JSON؟')) return;
        if (state.backendOnline) {
          try {
            await API.deleteAudit(btn.dataset.del);
            toast('تم حذف السجل');
            await refreshAll();
          } catch (err) { toast(err.message, 'error'); }
        } else {
          toast('الحذف من ملفات JSON يتطلب تشغيل الباك-إند المحلي.', 'error');
        }
      });
    });
  }

  async function commitPendingItem(rec) {
    const dispatches = [];
    if (rec.hasDispatch && Array.isArray(rec.dispatches) && rec.dispatches.length) {
      for (let i = 0; i < rec.dispatches.length; i++) {
        const d = { ...rec.dispatches[i] };
        if (d.invoiceImageDataUrl && d.invoiceImageDataUrl.startsWith('data:')) {
          const up = await API.uploadInvoice(`${rec.id || 'inv'}_${i + 1}.jpg`, d.invoiceImageDataUrl);
          d.invoiceImagePath = up.invoiceImagePath || '';
        }
        delete d.invoiceImageDataUrl;
        dispatches.push(d);
      }
    }
    let invoiceImagePath = rec.invoiceImagePath || '';
    if (rec.hasDispatch && !dispatches.length && rec.invoiceImageDataUrl && rec.invoiceImageDataUrl.startsWith('data:')) {
      const up = await API.uploadInvoice(`${rec.id || 'invoice'}.jpg`, rec.invoiceImageDataUrl);
      invoiceImagePath = up.invoiceImagePath || '';
    }
    const payload = { ...rec, id: '', invoiceImagePath, dispatches };
    delete payload.invoiceImageDataUrl;
    await API.createAudit(payload);
    LocalStore.deleteAudit(rec.id);
  }

  function renderPending() {
    const rows = LocalStore.listAudits({});
    state.pendingAudits = rows;
    const card = $('pendingCard');
    const body = $('pendingBody');
    $('pendingCountBadge').textContent = String(rows.length);
    if (!rows.length) {
      card.classList.add('hidden');
      body.innerHTML = '';
      return;
    }
    card.classList.remove('hidden');
    $('btnApproveAllPending').classList.toggle('hidden', !state.backendOnline);

    body.innerHTML = rows.map((a) => {
      const img = invoiceSrc(a);
      return `
      <tr>
        <td><strong class="num"><bdi>${esc(a.auditDate)}</bdi></strong><span class="cell-sub num"><bdi>${esc(a.auditTime)}</bdi></span></td>
        <td><span class="badge">${esc(a.shiftName)}</span></td>
        <td><bdi>${esc(a.supervisorName)}</bdi></td>
        <td><span class="badge badge-sku"><bdi>${esc(a.productCode)}</bdi></span> <bdi>${esc(a.productName)}</bdi></td>
        <td class="num-col"><strong>${fmtNum(a.producedQty)}</strong> ${esc(a.unit)}</td>
        <td>${a.hasDispatch ? `<span class="badge badge-ok">نعم</span> <bdi>${esc(a.warehouseName)}</bdi>` : '<span class="badge badge-no">لا</span>'}</td>
        <td class="num-col">${fmtNum(a.hasDispatch ? a.dispatchedQty : 0)}</td>
        <td>${img ? `<button type="button" class="btn btn-accent btn-xs" data-p-img="${esc(a.id)}">عرض</button>` : (a.invoiceNumber ? `<bdi>${esc(a.invoiceNumber)}</bdi>` : '—')}</td>
        <td class="row-actions">
          ${state.backendOnline ? `<button type="button" class="btn btn-primary btn-xs" data-p-approve="${esc(a.id)}">اعتماد</button>` : ''}
          <button type="button" class="btn btn-ghost btn-xs" data-p-edit="${esc(a.id)}">تعديل</button>
          <button type="button" class="btn btn-danger btn-xs" data-p-del="${esc(a.id)}">تخلي</button>
        </td>
      </tr>`;
    }).join('');

    body.querySelectorAll('[data-p-img]').forEach((btn) => {
      btn.addEventListener('click', () => {
        const rec = rows.find((x) => x.id === btn.dataset.pImg);
        if (rec) openInvoicesViewer(rec);
      });
    });
    body.querySelectorAll('[data-p-approve]').forEach((btn) => {
      btn.addEventListener('click', async () => {
        const rec = rows.find((x) => x.id === btn.dataset.pApprove);
        if (!rec) return;
        try {
          await commitPendingItem(rec);
          toast('تم اعتماد السجل وإضافته لملفات JSON');
          await refreshAll();
        } catch (err) { toast(err.message, 'error'); }
      });
    });
    body.querySelectorAll('[data-p-edit]').forEach((btn) => {
      btn.addEventListener('click', () => {
        const rec = rows.find((x) => x.id === btn.dataset.pEdit);
        if (rec) openAuditModal(rec);
      });
    });
    body.querySelectorAll('[data-p-del]').forEach((btn) => {
      btn.addEventListener('click', () => {
        if (!confirm('التخلي عن هذا السجل وحذفه من جدول الانتظار؟')) return;
        LocalStore.deleteAudit(btn.dataset.pDel);
        toast('تم التخلي عن السجل');
        renderPending();
      });
    });
  }

  function renderSummary() {
    const s = state.summary;
    if (!s) return;
    const totalProd = Math.max(1, s.totalProduced || 0);
    const totalDisp = s.totalDispatched || 0;
    const dispPct = s.totalProduced ? Math.round((totalDisp / totalProd) * 100) : 0;

    const whRows = [...(s.byWarehouse || [])].sort((a, b) => (b.dispatched || 0) - (a.dispatched || 0));
    const whMax = Math.max(1, totalDisp);

    const whSection = `
      <div class="card summary-full">
        <div class="card-head">
          <h2>ملخص المستودعات وعمليات الإخراج</h2>
          <span class="badge badge-ok">نسبة الإخراج الإجمالية: ${dispPct}% (${totalDisp} من ${s.totalProduced})</span>
        </div>
        ${whRows.length ? `
          <div class="wh-cards">
            ${whRows.map((w) => {
              const pct = Math.round(((w.dispatched || 0) / whMax) * 100);
              return `
                <div class="wh-card">
                  <div class="wh-card-head">
                    <span>${esc(w.label)}</span>
                    <span class="badge">${pct}%</span>
                  </div>
                  <div class="wh-stats">
                    <span>الكمية المصدّرة: <strong>${w.dispatched}</strong></span>
                    <span>العمليات: <strong>${w.count}</strong></span>
                  </div>
                  <div class="progress-track"><div class="progress-fill accent" style="width:${pct}%"></div></div>
                </div>`;
            }).join('')}
          </div>` : '<div class="empty-state">لا توجد عمليات إخراج للمستودعات حتى الآن.</div>'}
      </div>`;

    // مصفوفة الموديل × المستودع من السجلات المعتمدة
    const matrixMap = new Map();
    const whNamesSet = new Set();
    for (const a of (state.audits || [])) {
      if (!a.hasDispatch || !a.warehouseName) continue;
      whNamesSet.add(a.warehouseName);
      const pLabel = `${a.productCode} — ${a.productName}`;
      if (!matrixMap.has(pLabel)) matrixMap.set(pLabel, {});
      const row = matrixMap.get(pLabel);
      row[a.warehouseName] = (row[a.warehouseName] || 0) + Number(a.dispatchedQty || 0);
    }
    const whNames = Array.from(whNamesSet);
    const matrixSection = whNames.length ? `
      <div class="card summary-full">
        <h2>توزيع الموديلات على المستودعات</h2>
        <div class="table-wrap">
          <table>
            <thead>
              <tr>
                <th>الموديل / المنتج</th>
                ${whNames.map((w) => `<th>${esc(w)}</th>`).join('')}
                <th>إجمالي المصدّر</th>
              </tr>
            </thead>
            <tbody>
              ${Array.from(matrixMap.entries()).map(([prod, map]) => {
                const rowSum = whNames.reduce((acc, w) => acc + (map[w] || 0), 0);
                return `<tr>
                  <td><strong>${esc(prod)}</strong></td>
                  ${whNames.map((w) => `<td>${map[w] ? `<strong>${map[w]}</strong>` : '—'}</td>`).join('')}
                  <td><span class="badge badge-ok">${rowSum}</span></td>
                </tr>`;
              }).join('')}
            </tbody>
          </table>
        </div>
      </div>` : '';

    const groupCard = (title, rows) => {
      const sorted = [...(rows || [])].sort((a, b) => (b.produced || 0) - (a.produced || 0));
      return `
      <div class="card">
        <h2>${title}</h2>
        ${sorted.length ? `
          <div class="table-wrap">
            <table>
              <thead><tr><th>الاسم</th><th>السجلات</th><th>الإنتاج</th><th>المصدّر</th><th>المتبقي</th></tr></thead>
              <tbody>
                ${sorted.map((r) => `<tr><td>${esc(r.label)}</td><td>${r.count}</td><td>${r.produced}</td><td>${r.dispatched}</td><td><strong>${r.remaining}</strong></td></tr>`).join('')}
              </tbody>
            </table>
          </div>` : '<div class="empty-state">لا توجد بيانات</div>'}
      </div>`;
    };

    $('summaryGrid').innerHTML =
      whSection +
      matrixSection +
      groupCard('حسب الموديل / المنتج', s.byProduct) +
      groupCard('حسب فترة الدوام (الوردية)', s.byShift) +
      groupCard('حسب المشرف', s.bySupervisor);
  }

  function renderSettings() {
    const c = state.config;
    $('cfgAppName').value = c.appName || '';
    $('cfgDefaultUnit').value = c.defaultUnit || 'قطعة';
    $('cfgRequireInvoice').checked = !!c.requireInvoiceImageOnDispatch;
    $('cfgAllowExceed').checked = !!c.allowDispatchExceedProduced;

    renderMasterCard('cardSupervisors', 'المشرفون', 'supervisors', state.supervisors, (s) => `${s.role || ''}${s.phone ? ' • ' + s.phone : ''}`);
    renderMasterCard('cardProducts', 'الموديلات / المنتجات', 'products', state.products, (p) => `${p.code} • ${p.category || ''} • ${p.unit || ''}`);
    renderMasterCard('cardWarehouses', 'المستودعات', 'warehouses', state.warehouses, (w) => w.location || w.keeper || '');
    renderMasterCard('cardShifts', 'فترات الدوام (الورديات)', 'shifts', state.shifts, (sh) => `${sh.startTime} - ${sh.endTime}`);

    const cfWrap = $('customFieldsList');
    const cfs = c.customFields || [];
    cfWrap.innerHTML = cfs.length ? `
      <div class="master-list">
        ${cfs.map((f, i) => `
          <div class="master-item">
            <div>
              <strong>${esc(f.label)}</strong> <code>${esc(f.key)}</code>
              <small>النوع: ${esc(f.type)}${f.required ? ' • مطلوب' : ''}${f.options?.length ? ' • الخيارات: ' + esc(f.options.join(', ')) : ''}</small>
            </div>
            <button class="btn btn-danger btn-xs" data-del-cf="${i}">حذف</button>
          </div>
        `).join('')}
      </div>` : '<div class="empty-state">لا توجد حقول مخصصة بعد.</div>';

    cfWrap.querySelectorAll('[data-del-cf]').forEach((b) => {
      b.addEventListener('click', async () => {
        const idx = Number(b.dataset.delCf);
        const next = { ...state.config, customFields: state.config.customFields.filter((_, i) => i !== idx) };
        LocalStore.saveConfig(next);
        if (state.backendOnline) { try { await API.saveConfig(next); } catch {} }
        state.config = next;
        toast('تم حذف الحقل المخصص');
        renderSettings();
      });
    });
  }

  function renderMasterCard(elId, title, type, items, subFn) {
    const el = $(elId);
    el.innerHTML = `
      <div class="card-head">
        <h2>${title}</h2>
        <button class="btn btn-accent btn-xs" data-add-master="${type}">+ إضافة</button>
      </div>
      <div class="master-list">
        ${items.map((it) => `
          <div class="master-item">
            <div><strong>${esc(it.name)}</strong><small>${esc(subFn(it))}</small></div>
            <div class="row-actions">
              <button class="btn btn-ghost btn-xs" data-edit-master="${type}" data-id="${esc(it.id)}">تعديل</button>
              <button class="btn btn-danger btn-xs" data-del-master="${type}" data-id="${esc(it.id)}">حذف</button>
            </div>
          </div>`).join('')}
      </div>`;
    el.querySelector('[data-add-master]').addEventListener('click', () => openMasterModal(type, null));
    el.querySelectorAll('[data-edit-master]').forEach((b) => {
      b.addEventListener('click', () => {
        const item = items.find((x) => x.id === b.dataset.id);
        openMasterModal(type, item);
      });
    });
    el.querySelectorAll('[data-del-master]').forEach((b) => {
      b.addEventListener('click', async () => {
        if (!confirm('حذف هذا العنصر؟')) return;
        LocalStore.deleteMaster(type, b.dataset.id);
        if (state.backendOnline) { try { await API.deleteMaster(type, b.dataset.id); } catch {} }
        reloadFromLocal();
        toast('تم الحذف');
      });
    });
  }

  function detectShiftId(timeStr) {
    if (!timeStr) return state.shifts[0]?.id || '';
    const [hh, mm] = timeStr.split(':').map(Number);
    const mins = hh * 60 + mm;
    for (const s of state.shifts) {
      const [sh, sm] = s.startTime.split(':').map(Number);
      const [eh, em] = s.endTime.split(':').map(Number);
      const start = sh * 60 + sm;
      const end = eh * 60 + em;
      if (start <= end ? (mins >= start && mins < end) : (mins >= start || mins < end)) {
        return s.id;
      }
    }
    return state.shifts[0]?.id || '';
  }

  function renderAuditCustomFields(values = {}) {
    const wrap = $('aCustomFieldsWrap');
    const cfs = state.config.customFields || [];
    wrap.innerHTML = cfs.map((f) => {
      const val = values[f.key] !== undefined ? values[f.key] : (f.defaultValue || '');
      if (f.type === 'select') {
        return `<label><span>${esc(f.label)}${f.required ? ' *' : ''}</span>
          <select data-cf="${esc(f.key)}" ${f.required ? 'required' : ''}>
            ${(f.options || []).map((o) => `<option value="${esc(o)}" ${o === val ? 'selected' : ''}>${esc(o)}</option>`).join('')}
          </select></label>`;
      }
      if (f.type === 'boolean') {
        return `<label class="checkbox-label"><input type="checkbox" data-cf="${esc(f.key)}" ${val === 'true' ? 'checked' : ''} /><span>${esc(f.label)}</span></label>`;
      }
      return `<label><span>${esc(f.label)}${f.required ? ' *' : ''}</span>
        <input type="${f.type === 'number' ? 'number' : 'text'}" data-cf="${esc(f.key)}" value="${esc(val)}" ${f.required ? 'required' : ''} /></label>`;
    }).join('');
  }

  function updateRemainingPreview() {
    const prod = Number($('aProducedQty').value || 0);
    const disp = $('aHasDispatch').checked
      ? state.draftDispatches.reduce((s, d) => s + Number(d.qty || 0), 0)
      : 0;
    const rem = prod - disp;
    $('aTotalDispatchedPreview').textContent = fmtNum(disp);
    $('aRemainingPreview').textContent = fmtNum(rem);
    const bar = $('remainingBar');
    if (bar) bar.classList.toggle('is-negative', rem < 0);
  }

  function renderDraftDispatches() {
    const wrap = $('dispatchesList');
    if (!state.draftDispatches.length) {
      state.draftDispatches.push({
        warehouseId: state.warehouses[0]?.id || '',
        qty: '',
        invoiceNumber: '',
        invoiceImagePath: '',
        invoiceImageDataUrl: ''
      });
    }
    wrap.innerHTML = state.draftDispatches.map((d, idx) => {
      const preview = invoiceSrc(d);
      return `
        <div class="dispatch-row" data-d-idx="${idx}">
          <div class="dispatch-row-head">
            <span>فاتورة تصدير #${idx + 1}</span>
            ${state.draftDispatches.length > 1 ? `<button type="button" class="btn btn-danger btn-xs" data-d-remove="${idx}">حذف الفاتورة</button>` : ''}
          </div>
          <div class="form-grid">
            <label>
              <span>المستودع *</span>
              <select data-d-field="warehouseId">
                <option value="">اختر المستودع...</option>
                ${state.warehouses.map((w) => `<option value="${esc(w.id)}" ${w.id === d.warehouseId ? 'selected' : ''}>${esc(w.name)}</option>`).join('')}
              </select>
            </label>
            <label>
              <span>الكمية المصدّرة *</span>
              <input type="number" min="1" data-d-field="qty" value="${esc(d.qty)}" placeholder="مثال: 40" />
            </label>
            <label>
              <span>رقم الفاتورة</span>
              <input type="text" data-d-field="invoiceNumber" value="${esc(d.invoiceNumber)}" placeholder="INV-..." />
            </label>
            <label>
              <span>صورة الفاتورة</span>
              <input type="file" accept="image/*" data-d-file="${idx}" />
            </label>
          </div>
          ${preview ? `
            <div class="invoice-preview">
              <img src="${esc(preview)}" alt="معاينة الفاتورة" />
              <button type="button" class="btn btn-danger btn-xs" data-d-clear-img="${idx}">إزالة الصورة</button>
            </div>` : ''}
        </div>`;
    }).join('');

    wrap.querySelectorAll('[data-d-idx]').forEach((rowEl) => {
      const idx = Number(rowEl.dataset.dIdx);
      rowEl.querySelectorAll('[data-d-field]').forEach((inp) => {
        const eventName = inp.tagName === 'SELECT' ? 'change' : 'input';
        inp.addEventListener(eventName, () => {
          state.draftDispatches[idx][inp.dataset.dField] = inp.value;
          if (inp.dataset.dField === 'qty') updateRemainingPreview();
        });
      });
    });

    wrap.querySelectorAll('[data-d-file]').forEach((inp) => {
      inp.addEventListener('change', (ev) => {
        const idx = Number(inp.dataset.dFile);
        const file = ev.target.files?.[0];
        if (!file) return;
        const reader = new FileReader();
        reader.onload = () => {
          state.draftDispatches[idx].invoiceImageDataUrl = String(reader.result || '');
          state.draftDispatches[idx].invoiceImagePath = '';
          renderDraftDispatches();
          toast(`تم إرفاق صورة الفاتورة #${idx + 1}`);
        };
        reader.readAsDataURL(file);
      });
    });

    wrap.querySelectorAll('[data-d-clear-img]').forEach((btn) => {
      btn.addEventListener('click', () => {
        const idx = Number(btn.dataset.dClearImg);
        state.draftDispatches[idx].invoiceImageDataUrl = '';
        state.draftDispatches[idx].invoiceImagePath = '';
        renderDraftDispatches();
      });
    });

    wrap.querySelectorAll('[data-d-remove]').forEach((btn) => {
      btn.addEventListener('click', () => {
        const idx = Number(btn.dataset.dRemove);
        state.draftDispatches.splice(idx, 1);
        renderDraftDispatches();
        updateRemainingPreview();
      });
    });
  }

  function openAuditModal(rec = null) {
    $('auditModalTitle').textContent = rec ? 'تعديل سجل التدقيق' : 'تسجيل تدقيق إنتاج جديد';
    $('aId').value = rec ? rec.id : '';
    const now = new Date();
    const today = now.toISOString().slice(0, 10);
    const hhmm = now.toTimeString().slice(0, 5);

    $('aDate').value = rec ? rec.auditDate : today;
    $('aTime').value = rec ? rec.auditTime : hhmm;
    $('aShift').value = rec ? rec.shiftId : detectShiftId(hhmm);
    $('aSupervisor').value = rec ? rec.supervisorId : (state.supervisors[0]?.id || '');
    $('aProduct').value = rec ? rec.productId : (state.products[0]?.id || '');
    $('aProducedQty').value = rec ? rec.producedQty : '';
    $('aHasDispatch').checked = !!(rec && rec.hasDispatch);
    $('dispatchFields').classList.toggle('hidden', !$('aHasDispatch').checked);
    $('aNotes').value = rec ? rec.notes : '';

    if (rec && rec.hasDispatch) {
      state.draftDispatches = (Array.isArray(rec.dispatches) && rec.dispatches.length)
        ? rec.dispatches.map((d) => ({ ...d }))
        : [{
            warehouseId: rec.warehouseId || '',
            qty: rec.dispatchedQty || '',
            invoiceNumber: rec.invoiceNumber || '',
            invoiceImagePath: rec.invoiceImagePath || '',
            invoiceImageDataUrl: rec.invoiceImageDataUrl || ''
          }];
    } else {
      state.draftDispatches = [];
    }
    renderDraftDispatches();
    renderAuditCustomFields(rec?.customFields || {});
    updateRemainingPreview();
    openModal('auditModal');
  }

  function openMasterModal(type, item) {
    state.masterCtx = { type, id: item?.id || '' };
    const fields = $('masterFormFields');
    const titles = { supervisors: 'مشرف', products: 'موديل / منتج', warehouses: 'مستودع', shifts: 'فترة دوام', customField: 'حقل مخصص' };
    $('masterModalTitle').textContent = (item ? 'تعديل ' : 'إضافة ') + titles[type];

    if (type === 'supervisors') {
      fields.innerHTML = `
        <label><span>الاسم *</span><input name="name" type="text" required value="${esc(item?.name)}" /></label>
        <label><span>الدور</span><input name="role" type="text" value="${esc(item?.role || 'مشرف إنتاج')}" /></label>
        <label><span>الهاتف</span><input name="phone" type="text" value="${esc(item?.phone)}" /></label>`;
    } else if (type === 'products') {
      fields.innerHTML = `
        <label><span>رمز الموديل (مثال: DCL 43) *</span><input name="code" type="text" required value="${esc(item?.code)}" /></label>
        <label><span>اسم المنتج (مثال: دفاية) *</span><input name="name" type="text" required value="${esc(item?.name)}" /></label>
        <label><span>التصنيف</span><input name="category" type="text" value="${esc(item?.category)}" /></label>
        <label><span>الوحدة</span><input name="unit" type="text" value="${esc(item?.unit || state.config.defaultUnit || 'قطعة')}" /></label>`;
    } else if (type === 'warehouses') {
      fields.innerHTML = `
        <label><span>اسم المستودع *</span><input name="name" type="text" required value="${esc(item?.name)}" /></label>
        <label><span>الموقع</span><input name="location" type="text" value="${esc(item?.location)}" /></label>
        <label><span>أمين المستودع</span><input name="keeper" type="text" value="${esc(item?.keeper)}" /></label>`;
    } else if (type === 'shifts') {
      fields.innerHTML = `
        <label><span>اسم فترة الدوام (صباحي/مسائي/ليلي...) *</span><input name="name" type="text" required value="${esc(item?.name)}" /></label>
        <label><span>وقت البداية</span><input name="startTime" type="time" value="${esc(item?.startTime || '08:00')}" /></label>
        <label><span>وقت النهاية</span><input name="endTime" type="time" value="${esc(item?.endTime || '16:00')}" /></label>`;
    } else if (type === 'customField') {
      fields.innerHTML = `
        <label><span>مفتاح إنجليزي (مثال: batchNumber) *</span><input name="key" type="text" required placeholder="batchNumber" /></label>
        <label><span>الاسم الظاهر للمستخدم *</span><input name="label" type="text" required placeholder="رقم الدفعة" /></label>
        <label><span>النوع</span><select name="type">
          <option value="text">نص</option><option value="number">رقم</option><option value="select">قائمة خيارات</option><option value="boolean">نعم / لا</option>
        </select></label>
        <label><span>خيارات القائمة (مفصولة بفاصلة ,)</span><input name="options" type="text" placeholder="خيار 1, خيار 2" /></label>
        <label class="checkbox-label"><input name="required" type="checkbox" /><span>حقل مطلوب</span></label>`;
    }
    openModal('masterModal');
  }

  function openModal(id) {
    const modal = $(id);
    if (!modal) return;
    modal.classList.remove('hidden');
    document.body.classList.add('modal-open');
    const firstInput = modal.querySelector('input:not([type="hidden"]):not([readonly]), select, textarea');
    if (firstInput) setTimeout(() => firstInput.focus(), 40);
  }

  function closeModal(id) {
    const modal = $(id);
    if (!modal) return;
    modal.classList.add('hidden');
    const anyOpen = document.querySelector('.modal:not(.hidden)');
    if (!anyOpen) document.body.classList.remove('modal-open');
  }

  function updateActiveFiltersBadge() {
    const f = currentFilters();
    const count = [f.dateFrom, f.dateTo, f.supervisorId, f.productId, f.warehouseId, f.shiftId, f.hasDispatch]
      .filter((v) => String(v || '').trim() !== '').length;
    const badge = $('activeFiltersCount');
    if (!badge) return;
    badge.textContent = fmtNum(count);
    badge.classList.toggle('hidden', count === 0);
  }

  function openLanModal() {
    const input = $('lanUrlInput');
    const note = $('lanStatusNote');
    const info = state.lanInfo;
    if (info && info.lanUrl) {
      input.value = info.lanUrl;
      note.textContent = info.javaUrl
        ? `سيرفر الشبكة المحلية نشط ومربوط بسيرفر البيانات (${info.localIp}).`
        : `سيرفر الشبكة المحلية نشط على العنوان (${info.localIp}).`;
    } else {
      const origin = window.location.origin;
      const isLocalhost = /^https?:\/\/(localhost|127\.0\.0\.1)(:\d+)?$/i.test(origin);
      input.value = origin;
      note.textContent = isLocalhost
        ? 'أنت تتصفح حالياً عبر localhost. للدخول من الهاتف شغّل start-lan.bat أو استبدل localhost بعنوان IP جهازك على الواي فاي.'
        : 'الرابط جاهز للمشاركة مع أي جهاز متصل بنفس شبكة الواي فاي.';
    }
    openModal('lanModal');
  }

  async function copyLanUrl() {
    const input = $('lanUrlInput');
    const text = input.value;
    if (!text) return;
    try {
      if (navigator.clipboard && window.isSecureContext) {
        await navigator.clipboard.writeText(text);
      } else {
        input.select();
        input.setSelectionRange(0, text.length);
        document.execCommand('copy');
      }
      toast('تم نسخ رابط الشبكة المحلية');
    } catch {
      toast('حدّد الرابط وانسخه يدوياً', 'error');
    }
  }

  function applyDatePreset(preset) {
    const today = new Date();
    const toIso = (d) => {
      const y = d.getFullYear();
      const m = String(d.getMonth() + 1).padStart(2, '0');
      const day = String(d.getDate()).padStart(2, '0');
      return `${y}-${m}-${day}`;
    };
    const todayStr = toIso(today);
    if (preset === 'today') {
      $('fDateFrom').value = todayStr;
      $('fDateTo').value = todayStr;
    } else if (preset === 'week') {
      const d = new Date(today);
      d.setDate(d.getDate() - 6);
      $('fDateFrom').value = toIso(d);
      $('fDateTo').value = todayStr;
    } else if (preset === 'month') {
      const d = new Date(today.getFullYear(), today.getMonth(), 1);
      $('fDateFrom').value = toIso(d);
      $('fDateTo').value = todayStr;
    } else {
      $('fDateFrom').value = '';
      $('fDateTo').value = '';
    }
    document.querySelectorAll('[data-date-preset]').forEach((btn) => {
      btn.classList.toggle('active', btn.dataset.datePreset === preset);
    });
    updateActiveFiltersBadge();
    refreshAudits();
  }

  async function fetchStaticJson(relPath) {
    try {
      const res = await fetch(relPath);
      if (!res.ok) return null;
      return await res.json();
    } catch { return null; }
  }

  async function refreshAudits() {
    const filters = currentFilters();
    if (state.backendOnline) {
      const [audits, sum] = await Promise.all([API.listAudits(filters), API.summary(filters)]);
      state.audits = audits;
      state.summary = sum;
    } else {
      const raw = (await fetchStaticJson('../data base/audits.json')) || (await fetchStaticJson('data base/audits.json')) || [];
      const q = String(filters.q || '').trim().toLowerCase();
      state.audits = raw.filter((a) => {
        if (filters.dateFrom && a.auditDate < filters.dateFrom) return false;
        if (filters.dateTo && a.auditDate > filters.dateTo) return false;
        if (filters.supervisorId && a.supervisorId !== filters.supervisorId) return false;
        if (filters.productId && a.productId !== filters.productId) return false;
        if (filters.warehouseId && a.warehouseId !== filters.warehouseId) return false;
        if (filters.shiftId && a.shiftId !== filters.shiftId) return false;
        if (filters.hasDispatch === 'true' && !a.hasDispatch) return false;
        if (filters.hasDispatch === 'false' && a.hasDispatch) return false;
        if (q) {
          const hay = `${a.supervisorName} ${a.productCode} ${a.productName} ${a.warehouseName} ${a.shiftName} ${a.invoiceNumber} ${a.notes}`.toLowerCase();
          if (!hay.includes(q)) return false;
        }
        return true;
      });
      state.summary = LocalStore.summarize(state.audits);
    }
    renderKpis(state.summary);
    renderAudits();
    renderSummary();
  }

  async function refreshAll() {
    renderPending();
    await refreshAudits();
  }

  function reloadFromLocal() {
    const boot = LocalStore.bootstrap();
    state.config = boot.config;
    state.supervisors = boot.supervisors;
    state.products = boot.products;
    state.warehouses = boot.warehouses;
    state.shifts = boot.shifts;
    applyTheme(state.config);
    populateDropdowns();
    renderSettings();
    renderPending();
  }

  async function init() {
    reloadFromLocal();
    const [online, lanInfo] = await Promise.all([API.health(), API.lanInfo()]);
    state.backendOnline = online;
    state.lanInfo = lanInfo;
    const badge = $('connBadge');
    const badgeText = $('connBadgeText');
    if (online) {
      if (badgeText) badgeText.textContent = lanInfo?.viaLanProxy ? 'متصل عبر الشبكة المحلية' : 'متصل بالسيرفر المحلي';
      else badge.textContent = 'متصل بالسيرفر المحلي';
      badge.className = 'status-pill status-ok';
      $('lblImportZip').classList.remove('hidden');
      try {
        const boot = await API.bootstrap();
        if (boot?.config) {
          LocalStore.saveConfig(boot.config);
          state.config = boot.config;
          applyTheme(boot.config);
        }
        if (boot?.supervisors?.length) { localStorage.setItem('inv_supervisors_v1', JSON.stringify(boot.supervisors)); }
        if (boot?.products?.length) { localStorage.setItem('inv_products_v1', JSON.stringify(boot.products)); }
        if (boot?.warehouses?.length) { localStorage.setItem('inv_warehouses_v1', JSON.stringify(boot.warehouses)); }
        if (boot?.shifts?.length) { localStorage.setItem('inv_shifts_v1', JSON.stringify(boot.shifts)); }
        reloadFromLocal();
      } catch {}
    } else {
      if (badgeText) badgeText.textContent = 'وضع العمل المحلي';
      else badge.textContent = 'وضع العمل المحلي';
      badge.className = 'status-pill status-local';
      $('lblImportZip').classList.add('hidden');
    }
    updateActiveFiltersBadge();
    await refreshAll();
  }

  function bindEvents() {
    document.querySelectorAll('.tab').forEach((btn) => {
      btn.addEventListener('click', () => {
        document.querySelectorAll('.tab').forEach((b) => {
          b.classList.remove('active');
          b.setAttribute('aria-selected', 'false');
        });
        document.querySelectorAll('.tab-panel').forEach((p) => p.classList.remove('active'));
        btn.classList.add('active');
        btn.setAttribute('aria-selected', 'true');
        $('tab-' + btn.dataset.tab).classList.add('active');
      });
    });

    document.querySelectorAll('[data-close]').forEach((el) => {
      el.addEventListener('click', () => closeModal(el.dataset.close));
    });

    document.addEventListener('keydown', (ev) => {
      if (ev.key === 'Escape') {
        const openModals = document.querySelectorAll('.modal:not(.hidden)');
        if (openModals.length) {
          closeModal(openModals[openModals.length - 1].id);
        }
      }
    });

    $('btnLanAccess')?.addEventListener('click', openLanModal);
    $('btnCopyLanUrl')?.addEventListener('click', copyLanUrl);
    $('btnNewAudit').addEventListener('click', () => openAuditModal(null));
    $('btnEmptyNewAudit')?.addEventListener('click', () => openAuditModal(null));

    $('btnToggleFilters')?.addEventListener('click', () => {
      const drawer = $('advancedFiltersWrap');
      const isHidden = drawer.classList.toggle('hidden');
      $('btnToggleFilters').setAttribute('aria-expanded', String(!isHidden));
    });

    document.querySelectorAll('[data-date-preset]').forEach((btn) => {
      btn.addEventListener('click', () => applyDatePreset(btn.dataset.datePreset));
    });

    let searchTimer = null;
    $('fQuery').addEventListener('input', () => {
      clearTimeout(searchTimer);
      searchTimer = setTimeout(refreshAudits, 220);
    });

    ['fDateFrom', 'fDateTo', 'fSupervisor', 'fProduct', 'fWarehouse', 'fShift', 'fDispatch'].forEach((id) => {
      $(id).addEventListener('change', () => {
        if (id === 'fDateFrom' || id === 'fDateTo') {
          document.querySelectorAll('[data-date-preset]').forEach((b) => b.classList.remove('active'));
        }
        updateActiveFiltersBadge();
        refreshAudits();
      });
    });

    $('btnApplyFilters').addEventListener('click', () => {
      updateActiveFiltersBadge();
      refreshAudits();
    });
    $('btnResetFilters').addEventListener('click', () => {
      ['fQuery', 'fDateFrom', 'fDateTo', 'fSupervisor', 'fProduct', 'fWarehouse', 'fShift', 'fDispatch'].forEach((id) => $(id).value = '');
      document.querySelectorAll('[data-date-preset]').forEach((b) => b.classList.toggle('active', b.dataset.datePreset === 'all'));
      updateActiveFiltersBadge();
      refreshAudits();
    });

    $('btnExportZip').addEventListener('click', () => {
      try {
        const { blob, count, imagesCount } = LocalStore.buildExportZipBlob();
        const url = URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = `factory-audits-${new Date().toISOString().slice(0, 10)}.zip`;
        document.body.appendChild(a);
        a.click();
        a.remove();
        setTimeout(() => URL.revokeObjectURL(url), 1500);
        toast(`تم تصدير ${count} سجل و ${imagesCount} صورة في ملف ZIP`);
      } catch (err) { toast(err.message, 'error'); }
    });

    $('importZipInput').addEventListener('change', async (ev) => {
      const file = ev.target.files?.[0];
      ev.target.value = '';
      if (!file) return;
      try {
        const res = await API.importZip(file);
        toast(`تم الاستيراد إلى الباك-إند: +${res.auditsAdded} جديد، ${res.auditsUpdated} محدث، ${res.imagesSaved} صورة`);
        if (res.warnings?.length) console.warn('Import warnings:', res.warnings);
        await refreshAll();
      } catch (err) { toast('فشل استيراد ZIP: ' + err.message, 'error'); }
    });

    $('btnApproveAllPending').addEventListener('click', async () => {
      const rows = LocalStore.listAudits({});
      if (!rows.length) return;
      let ok = 0;
      for (const rec of rows) {
        try { await commitPendingItem(rec); ok++; } catch (err) { toast(err.message, 'error'); break; }
      }
      if (ok > 0) toast(`تم اعتماد ${ok} سجل إلى ملفات JSON`);
      await refreshAll();
    });

    $('btnExportCsv').addEventListener('click', () => {
      const csv = LocalStore.exportCsvText(state.audits);
      const blob = new Blob([csv], { type: 'text/csv;charset=utf-8' });
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = `production-audits-${new Date().toISOString().slice(0, 10)}.csv`;
      document.body.appendChild(a);
      a.click();
      a.remove();
      setTimeout(() => URL.revokeObjectURL(url), 1500);
    });

    $('btnClearLocal').addEventListener('click', () => {
      if (!confirm('تأكد أنك قمت بتصدير ZIP أولاً! هل تريد التخلي عن كل السجلات في جدول الانتظار؟')) return;
      LocalStore.clearAudits();
      renderPending();
      toast('تم مسح جدول الانتظار');
    });

    $('aHasDispatch').addEventListener('change', () => {
      $('dispatchFields').classList.toggle('hidden', !$('aHasDispatch').checked);
      if ($('aHasDispatch').checked) renderDraftDispatches();
      updateRemainingPreview();
    });
    $('btnAddDispatchRow').addEventListener('click', () => {
      state.draftDispatches.push({
        warehouseId: state.warehouses[0]?.id || '',
        qty: '',
        invoiceNumber: '',
        invoiceImagePath: '',
        invoiceImageDataUrl: ''
      });
      renderDraftDispatches();
      updateRemainingPreview();
    });
    $('aProducedQty').addEventListener('input', updateRemainingPreview);
    $('aTime').addEventListener('change', () => {
      if (!$('aId').value) $('aShift').value = detectShiftId($('aTime').value);
    });

    $('auditForm').addEventListener('submit', (ev) => {
      ev.preventDefault();
      const customFields = {};
      $('aCustomFieldsWrap').querySelectorAll('[data-cf]').forEach((el) => {
        customFields[el.dataset.cf] = el.type === 'checkbox' ? String(el.checked) : el.value;
      });
      const hasDispatch = $('aHasDispatch').checked;
      const payload = {
        id: $('aId').value || '',
        auditDate: $('aDate').value,
        auditTime: $('aTime').value,
        shiftId: $('aShift').value,
        supervisorId: $('aSupervisor').value,
        productId: $('aProduct').value,
        producedQty: Number($('aProducedQty').value || 0),
        hasDispatch,
        dispatches: hasDispatch ? state.draftDispatches.map((d) => ({ ...d, qty: Number(d.qty || 0) })) : [],
        notes: $('aNotes').value,
        customFields
      };
      try {
        LocalStore.saveAudit(payload);
        closeModal('auditModal');
        toast(payload.id ? 'تم تحديث السجل في جدول الانتظار' : 'تمت إضافة السجل إلى جدول الانتظار (localStorage)');
        renderPending();
      } catch (err) { toast(err.message, 'error'); }
    });

    $('btnSaveConfig').addEventListener('click', async () => {
      const next = {
        ...state.config,
        appName: $('cfgAppName').value,
        defaultUnit: $('cfgDefaultUnit').value,
        requireInvoiceImageOnDispatch: $('cfgRequireInvoice').checked,
        allowDispatchExceedProduced: $('cfgAllowExceed').checked
      };
      LocalStore.saveConfig(next);
      if (state.backendOnline) { try { await API.saveConfig(next); } catch {} }
      state.config = next;
      applyTheme(next);
      toast('تم حفظ الإعدادات');
    });

    $('btnAddCustomField').addEventListener('click', () => openMasterModal('customField', null));

    $('masterForm').addEventListener('submit', async (ev) => {
      ev.preventDefault();
      const fd = new FormData($('masterForm'));
      const ctx = state.masterCtx;
      try {
        if (ctx.type === 'customField') {
          const opts = String(fd.get('options') || '').split(',').map((s) => s.trim()).filter(Boolean);
          const newField = {
            key: String(fd.get('key') || '').trim(),
            label: String(fd.get('label') || '').trim(),
            type: String(fd.get('type') || 'text'),
            required: fd.get('required') === 'on',
            options: opts,
            defaultValue: opts[0] || ''
          };
          const next = { ...state.config, customFields: [...(state.config.customFields || []), newField] };
          LocalStore.saveConfig(next);
          if (state.backendOnline) { try { await API.saveConfig(next); } catch {} }
          closeModal('masterModal');
          reloadFromLocal();
          toast('تمت إضافة الحقل المخصص');
          return;
        }
        const obj = { id: ctx.id, active: true };
        fd.forEach((v, k) => obj[k] = v);
        const saved = LocalStore.saveMaster(ctx.type, obj);
        if (state.backendOnline) { try { await API.saveMaster(ctx.type, saved); } catch {} }
        closeModal('masterModal');
        reloadFromLocal();
        toast('تم الحفظ بنجاح');
      } catch (err) { toast(err.message, 'error'); }
    });
  }

  bindEvents();
  init();
})();
