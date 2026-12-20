/**
 * تخزين محلي في المتصفح (localStorage) للعمل على GitHub Pages بدون باك-إند،
 * وتصدير كل السجلات وصور الفواتير إلى حزمة ZIP جاهزة للاستيراد في Java Backend.
 */
window.LocalStore = (() => {
  const KEYS = {
    config: 'inv_cfg_v1',
    supervisors: 'inv_supervisors_v1',
    products: 'inv_products_v1',
    warehouses: 'inv_warehouses_v1',
    shifts: 'inv_shifts_v1',
    audits: 'inv_audits_v1'
  };

  const DEFAULTS = {
    config: {
      appName: 'نظام مراقبة إنتاج المصنع',
      subtitle: 'تدقيق الإنتاج اليومي، الورديات، والإخراج إلى المستودعات',
      defaultUnit: 'قطعة',
      requireInvoiceImageOnDispatch: false,
      allowDispatchExceedProduced: false,
      maxInvoiceSizeMb: 8,
      theme: {},
      customFields: [
        { key: 'productionLine', label: 'خط الإنتاج', type: 'select', required: false, options: ['الخط 1', 'الخط 2', 'الخط 3'], defaultValue: 'الخط 1' },
        { key: 'qualityStatus', label: 'حالة الفحص', type: 'select', required: false, options: ['ممتاز', 'مقبول', 'يحتاج مراجعة'], defaultValue: 'ممتاز' }
      ]
    },
    supervisors: [
      { id: 'sup_01', name: 'محمد خالد', role: 'مشرف إنتاج', phone: '', active: true },
      { id: 'sup_02', name: 'أحمد العلي', role: 'مدقق كميات', phone: '', active: true }
    ],
    products: [
      { id: 'prd_dcl43', code: 'DCL 43', name: 'دفاية', category: 'تدفئة', unit: 'قطعة', active: true },
      { id: 'prd_dcl44', code: 'DCL 44', name: 'دفاية زيت', category: 'تدفئة', unit: 'قطعة', active: true }
    ],
    warehouses: [
      { id: 'wh_main', name: 'المستودع الرئيسي', location: 'المنطقة الصناعية - قسم أ', keeper: '', active: true },
      { id: 'wh_branch1', name: 'مستودع التوزيع 1', location: 'وسط المدينة', keeper: '', active: true }
    ],
    shifts: [
      { id: 'shf_morning', name: 'صباحي', startTime: '08:00', endTime: '16:00', color: '#1f8a4c', active: true },
      { id: 'shf_evening', name: 'مسائي', startTime: '16:00', endTime: '00:00', color: '#b19154', active: true },
      { id: 'shf_night', name: 'ليلي', startTime: '00:00', endTime: '08:00', color: '#6d191b', active: true }
    ],
    audits: []
  };

  function read(key) {
    try {
      const raw = localStorage.getItem(KEYS[key]);
      if (!raw) return structuredClone(DEFAULTS[key]);
      return JSON.parse(raw);
    } catch {
      return structuredClone(DEFAULTS[key]);
    }
  }

  function write(key, value) {
    localStorage.setItem(KEYS[key], JSON.stringify(value));
    return value;
  }

  function uid(prefix) {
    return `${prefix}_${Date.now().toString(36)}_${Math.random().toString(36).slice(2, 6)}`;
  }

  function bootstrap() {
    return {
      config: read('config'),
      supervisors: read('supervisors'),
      products: read('products'),
      warehouses: read('warehouses'),
      shifts: read('shifts')
    };
  }

  function saveMaster(type, item) {
    const list = read(type);
    const next = { ...item, id: item.id || uid(type.slice(0, 3)), active: true };
    const idx = list.findIndex((x) => x.id === next.id);
    if (idx >= 0) list[idx] = next;
    else list.push(next);
    write(type, list);
    return next;
  }

  function deleteMaster(type, id) {
    write(type, read(type).filter((x) => x.id !== id));
  }

  function enrichAudit(payload) {
    const sups = read('supervisors');
    const prods = read('products');
    const whs = read('warehouses');
    const shifts = read('shifts');
    const cfg = read('config');

    const sup = sups.find((x) => x.id === payload.supervisorId);
    const prod = prods.find((x) => x.id === payload.productId);
    const wh = whs.find((x) => x.id === payload.warehouseId);
    const sh = shifts.find((x) => x.id === payload.shiftId);

    const producedQty = Number(payload.producedQty || 0);
    const hasDispatch = !!payload.hasDispatch;

    if (producedQty < 0) throw new Error('الكمية المنتجة لا يمكن أن تكون سالبة.');
    if (!sup) throw new Error('يرجى اختيار المشرف.');
    if (!prod) throw new Error('يرجى اختيار الموديل/المنتج.');
    if (!sh) throw new Error('يرجى اختيار فترة الدوام.');

    let dispatches = [];
    let dispatchedQty = 0;
    let warehouseId = '';
    let warehouseName = '';
    let invoiceNumber = '';
    let invoiceImagePath = '';
    let invoiceImageDataUrl = '';

    if (hasDispatch) {
      const rawList = Array.isArray(payload.dispatches) && payload.dispatches.length
        ? payload.dispatches
        : [{
            warehouseId: payload.warehouseId || '',
            qty: payload.dispatchedQty || 0,
            invoiceNumber: payload.invoiceNumber || '',
            invoiceImagePath: payload.invoiceImagePath || '',
            invoiceImageDataUrl: payload.invoiceImageDataUrl || ''
          }];

      const whNames = [];
      const invNums = [];
      for (const d of rawList) {
        const wh = whs.find((x) => x.id === d.warehouseId || x.name === d.warehouseName);
        if (!wh) throw new Error('كل فاتورة تصدير يجب أن تحدد المستودع.');
        const q = Number(d.qty || 0);
        if (q <= 0) throw new Error('الكمية المصدّرة في كل فاتورة يجب أن تكون أكبر من صفر.');
        if (cfg.requireInvoiceImageOnDispatch && !d.invoiceImageDataUrl && !d.invoiceImagePath) {
          throw new Error('إرفاق صورة الفاتورة إلزامي لكل فاتورة تصدير.');
        }
        dispatches.push({
          warehouseId: wh.id,
          warehouseName: wh.name,
          qty: q,
          invoiceNumber: String(d.invoiceNumber || ''),
          invoiceImagePath: String(d.invoiceImagePath || ''),
          invoiceImageDataUrl: String(d.invoiceImageDataUrl || '')
        });
        dispatchedQty += q;
        if (!whNames.includes(wh.name)) whNames.push(wh.name);
        if (d.invoiceNumber) invNums.push(String(d.invoiceNumber));
      }

      if (!cfg.allowDispatchExceedProduced && dispatchedQty > producedQty) {
        throw new Error('إجمالي الكمية المصدّرة لا يمكن أن يتجاوز الكمية المنتجة.');
      }
      warehouseId = dispatches[0].warehouseId;
      warehouseName = whNames.join('، ');
      invoiceNumber = invNums.join('، ');
      const firstImg = dispatches.find((x) => x.invoiceImageDataUrl || x.invoiceImagePath);
      if (firstImg) {
        invoiceImagePath = firstImg.invoiceImagePath;
        invoiceImageDataUrl = firstImg.invoiceImageDataUrl;
      }
    }

    const nowIso = new Date().toISOString();
    return {
      id: payload.id || uid('aud'),
      auditDate: payload.auditDate || nowIso.slice(0, 10),
      auditTime: payload.auditTime || '08:00',
      shiftId: sh.id,
      shiftName: sh.name,
      supervisorId: sup.id,
      supervisorName: sup.name,
      productId: prod.id,
      productCode: prod.code,
      productName: prod.name,
      unit: prod.unit || cfg.defaultUnit || 'قطعة',
      producedQty,
      hasDispatch,
      warehouseId,
      warehouseName,
      dispatchedQty,
      remainingQty: producedQty - dispatchedQty,
      invoiceNumber,
      invoiceImagePath,
      invoiceImageDataUrl,
      dispatches,
      notes: String(payload.notes || ''),
      customFields: payload.customFields || {},
      createdAt: payload.createdAt || nowIso,
      updatedAt: nowIso
    };
  }

  function listAudits(filters = {}) {
    const q = String(filters.q || '').trim().toLowerCase();
    return read('audits').filter((a) => {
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
    }).sort((a, b) => (`${b.auditDate} ${b.auditTime}`).localeCompare(`${a.auditDate} ${a.auditTime}`));
  }

  function saveAudit(payload) {
    const list = read('audits');
    const existing = payload.id ? list.find((x) => x.id === payload.id) : null;
    const rec = enrichAudit({ ...existing, ...payload });
    const idx = list.findIndex((x) => x.id === rec.id);
    if (idx >= 0) list[idx] = rec;
    else list.push(rec);
    write('audits', list);
    return rec;
  }

  function deleteAudit(id) {
    write('audits', read('audits').filter((x) => x.id !== id));
  }

  function clearAudits() {
    write('audits', []);
  }

  function summarize(rows) {
    const byProd = new Map(), byWh = new Map(), byShift = new Map(), bySup = new Map();
    const addTo = (map, key, label, p, d) => {
      if (!map.has(key)) map.set(key, { key, label, count: 0, produced: 0, dispatched: 0, remaining: 0 });
      const g = map.get(key);
      g.count++; g.produced += p; g.dispatched += d; g.remaining = g.produced - g.dispatched;
    };
    let totalProduced = 0, totalDispatched = 0, dispatchCount = 0, invoicesCount = 0;
    for (const a of rows) {
      const p = Number(a.producedQty || 0);
      const d = a.hasDispatch ? Number(a.dispatchedQty || 0) : 0;
      totalProduced += p; totalDispatched += d;
      if (a.hasDispatch) dispatchCount++;
      if (a.invoiceImageDataUrl || a.invoiceImagePath) invoicesCount++;
      addTo(byProd, a.productId || a.productCode, `${a.productCode} - ${a.productName}`, p, d);
      if (a.hasDispatch) addTo(byWh, a.warehouseId || a.warehouseName, a.warehouseName || 'غير محدد', p, d);
      addTo(byShift, a.shiftId || a.shiftName, a.shiftName || 'غير محدد', p, d);
      addTo(bySup, a.supervisorId || a.supervisorName, a.supervisorName || 'غير محدد', p, d);
    }
    return {
      totalAudits: rows.length,
      totalProduced,
      totalDispatched,
      totalRemaining: totalProduced - totalDispatched,
      dispatchCount,
      invoicesCount,
      byProduct: Array.from(byProd.values()),
      byWarehouse: Array.from(byWh.values()),
      byShift: Array.from(byShift.values()),
      bySupervisor: Array.from(bySup.values())
    };
  }

  function buildExportZipBlob() {
    const rawAudits = read('audits');
    if (!rawAudits.length) throw new Error('لا توجد سجلات محلية للتصدير.');

    const entries = [];
    const cleanAudits = rawAudits.map((a) => {
      const copy = { ...a };
      if (Array.isArray(copy.dispatches) && copy.dispatches.length) {
        copy.dispatches = copy.dispatches.map((d, idx) => {
          const dc = { ...d };
          if (dc.invoiceImageDataUrl && dc.invoiceImageDataUrl.startsWith('data:')) {
            const { bytes, ext } = ZipWriter.dataUrlToBytes(dc.invoiceImageDataUrl);
            const zipImgPath = `invoices/${copy.id}_${idx + 1}.${ext}`;
            entries.push({ name: zipImgPath, bytes });
            dc.invoiceImagePath = zipImgPath;
            if (idx === 0 && !copy.invoiceImagePath) copy.invoiceImagePath = zipImgPath;
          }
          delete dc.invoiceImageDataUrl;
          return dc;
        });
      } else if (copy.invoiceImageDataUrl && copy.invoiceImageDataUrl.startsWith('data:')) {
        const { bytes, ext } = ZipWriter.dataUrlToBytes(copy.invoiceImageDataUrl);
        const zipImgPath = `invoices/${copy.id}.${ext}`;
        entries.push({ name: zipImgPath, bytes });
        copy.invoiceImagePath = zipImgPath;
      }
      delete copy.invoiceImageDataUrl;
      return copy;
    });

    entries.push({
      name: 'audits.json',
      text: JSON.stringify(cleanAudits, null, 2)
    });

    entries.push({
      name: 'master-data.json',
      text: JSON.stringify({
        config: read('config'),
        supervisors: read('supervisors'),
        products: read('products'),
        warehouses: read('warehouses'),
        shifts: read('shifts')
      }, null, 2)
    });

    return {
      blob: ZipWriter.build(entries),
      count: cleanAudits.length,
      imagesCount: entries.length - 2
    };
  }

  function exportCsvText(rows) {
    const esc = (v) => {
      const s = String(v ?? '').replace(/"/g, '""');
      return /[",\n\r]/.test(s) ? `"${s}"` : s;
    };
    const header = 'المعرف,التاريخ,الساعة,فترة الدوام,المشرف,رمز الموديل,اسم المنتج,الوحدة,الكمية المنتجة,تم إخراج؟,المستودع,الكمية المصدّرة,المتبقي بالمصنع,رقم الفاتورة,ملاحظات';
    const lines = rows.map((a) => [
      a.id, a.auditDate, a.auditTime, a.shiftName, a.supervisorName, a.productCode, a.productName,
      a.unit, a.producedQty, a.hasDispatch ? 'نعم' : 'لا', a.warehouseName,
      a.hasDispatch ? a.dispatchedQty : 0, a.remainingQty, a.invoiceNumber, a.notes
    ].map(esc).join(','));
    return '\uFEFF' + [header, ...lines].join('\n');
  }

  return {
    bootstrap,
    saveConfig: (c) => write('config', c),
    saveMaster,
    deleteMaster,
    listAudits,
    saveAudit,
    deleteAudit,
    clearAudits,
    summarize,
    buildExportZipBlob,
    exportCsvText
  };
})();
