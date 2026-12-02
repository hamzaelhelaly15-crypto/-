import {useEffect, useMemo, useState} from 'react';
import {User} from 'firebase/auth';
import {Eye, LogOut, PenLine, Plus} from 'lucide-react';
import {ContractsWorkspace} from './components/ContractsWorkspace';
import {GoogleSignInButton} from './components/GoogleSignInButton';
import {InvoiceEditor} from './components/InvoiceEditor';
import {InvoicePreview} from './components/InvoicePreview';
import {InvoiceTracker, StatusFilter} from './components/InvoiceTracker';
import {ReportsWorkspace} from './components/ReportsWorkspace';
import {INITIAL_CONTRACTS, INITIAL_REPORT} from './data/seedContracts';
import {
  DEFAULT_BANK_PAYMENT_TERMS,
  DEFAULT_SENDER_PROFILE,
  EMPTY_EXPORT_DETAILS,
  INITIAL_INVOICES,
} from './data/seedInvoices';
import {
  ClientDetails,
  ContractDocument,
  DOCUMENT_TYPES,
  DocumentType,
  Invoice,
  InvoiceStatus,
  OperationalReport,
  SenderProfile,
} from './types/invoice';
import {
  addDaysToIso,
  createNewId,
  generateNextDocumentNumber,
  getTodayIso,
} from './utils/invoiceMath';
import {
  googleSignIn,
  initAuth,
  logoutGoogle,
} from './utils/googleAuth';

const STORAGE_INVOICES_KEY = 'natlog_pipeline_docs_v2';
const STORAGE_SENDER_KEY = 'natlog_pipeline_sender_v2';
const STORAGE_CONTRACTS_KEY = 'natlog_pipeline_contracts_v2';
const STORAGE_REPORT_KEY = 'natlog_pipeline_report_v2';

type AppView = 'builder' | 'tracker' | 'reports' | 'contracts';
type MobilePane = 'edit' | 'preview';

function loadStoredInvoices(): Invoice[] {
  try {
    const raw = localStorage.getItem(STORAGE_INVOICES_KEY);
    if (!raw) return INITIAL_INVOICES;
    const parsed = JSON.parse(raw);
    return Array.isArray(parsed) && parsed.length > 0 ? parsed : INITIAL_INVOICES;
  } catch {
    return INITIAL_INVOICES;
  }
}

function loadStoredSender(): SenderProfile {
  try {
    const raw = localStorage.getItem(STORAGE_SENDER_KEY);
    if (!raw) return DEFAULT_SENDER_PROFILE;
    return {...DEFAULT_SENDER_PROFILE, ...JSON.parse(raw)};
  } catch {
    return DEFAULT_SENDER_PROFILE;
  }
}

function loadStoredContracts(): ContractDocument[] {
  try {
    const raw = localStorage.getItem(STORAGE_CONTRACTS_KEY);
    if (!raw) return INITIAL_CONTRACTS;
    const parsed = JSON.parse(raw);
    return Array.isArray(parsed) && parsed.length > 0 ? parsed : INITIAL_CONTRACTS;
  } catch {
    return INITIAL_CONTRACTS;
  }
}

function loadStoredReport(): OperationalReport {
  try {
    const raw = localStorage.getItem(STORAGE_REPORT_KEY);
    if (!raw) return INITIAL_REPORT;
    return {...INITIAL_REPORT, ...JSON.parse(raw)};
  } catch {
    return INITIAL_REPORT;
  }
}

const STATUS_LABEL_AR: Record<InvoiceStatus, string> = {
  draft: 'مسودة',
  sent: 'مُرسلة',
  paid: 'مدفوعة',
};

export default function App() {
  const [invoices, setInvoices] = useState<Invoice[]>(loadStoredInvoices);
  const [defaultSender, setDefaultSender] =
    useState<SenderProfile>(loadStoredSender);
  const [contracts, setContracts] =
    useState<ContractDocument[]>(loadStoredContracts);
  const [report, setReport] = useState<OperationalReport>(loadStoredReport);

  const [activeInvoiceId, setActiveInvoiceId] = useState<string>(() => {
    const initial = loadStoredInvoices();
    return initial[0]?.id ?? '';
  });
  const [activeContractId, setActiveContractId] = useState<string>(() => {
    const initial = loadStoredContracts();
    return initial[0]?.id ?? '';
  });

  const [view, setView] = useState<AppView>('builder');
  const [trackerFilter, setTrackerFilter] = useState<StatusFilter>('all');
  const [mobilePane, setMobilePane] = useState<MobilePane>('edit');

  const [googleUser, setGoogleUser] = useState<User | null>(null);
  const [googleToken, setGoogleToken] = useState<string | null>(null);
  const [needsAuth, setNeedsAuth] = useState<boolean>(true);
  const [isSigningIn, setIsSigningIn] = useState<boolean>(false);

  useEffect(() => {
    const unsubscribe = initAuth(
      (user, token) => {
        setGoogleUser(user);
        setGoogleToken(token);
        setNeedsAuth(false);
      },
      () => {
        setGoogleToken(null);
        setNeedsAuth(true);
      }
    );
    return unsubscribe;
  }, []);

  const handleGoogleSignIn = async (): Promise<string | null> => {
    setIsSigningIn(true);
    try {
      const res = await googleSignIn();
      if (res) {
        setGoogleUser(res.user);
        setGoogleToken(res.accessToken);
        setNeedsAuth(false);
        return res.accessToken;
      }
      return null;
    } catch {
      return null;
    } finally {
      setIsSigningIn(false);
    }
  };

  const handleGoogleSignOut = async (): Promise<void> => {
    await logoutGoogle();
    setGoogleUser(null);
    setGoogleToken(null);
    setNeedsAuth(true);
  };

  useEffect(() => {
    try {
      localStorage.setItem(STORAGE_INVOICES_KEY, JSON.stringify(invoices));
    } catch {
      // Ignore storage quota errors
    }
  }, [invoices]);

  useEffect(() => {
    try {
      localStorage.setItem(STORAGE_SENDER_KEY, JSON.stringify(defaultSender));
    } catch {
      // Ignore storage quota errors
    }
  }, [defaultSender]);

  useEffect(() => {
    try {
      localStorage.setItem(STORAGE_CONTRACTS_KEY, JSON.stringify(contracts));
    } catch {
      // Ignore storage quota errors
    }
  }, [contracts]);

  useEffect(() => {
    try {
      localStorage.setItem(STORAGE_REPORT_KEY, JSON.stringify(report));
    } catch {
      // Ignore storage quota errors
    }
  }, [report]);

  const activeInvoice = useMemo(
    () => invoices.find((inv) => inv.id === activeInvoiceId) ?? invoices[0],
    [invoices, activeInvoiceId]
  );

  const savedClients = useMemo<ClientDetails[]>(() => {
    const byName = new Map<string, ClientDetails>();
    for (const inv of invoices) {
      const key = inv.client.name.trim();
      if (key && !byName.has(key)) {
        byName.set(key, inv.client);
      }
    }
    return Array.from(byName.values());
  }, [invoices]);

  const handleCreateNewDocument = (docType: DocumentType = 'rfq') => {
    const today = getTodayIso();
    const serial = generateNextDocumentNumber(invoices, docType);
    const isAgroDefault =
      activeInvoice?.activityCategory === 'agro' || docType === 'rfq';

    const newDoc: Invoice = {
      id: createNewId(docType),
      docType,
      invoiceNumber: serial,
      linkedRefNumber: '',
      blReference: `BL-${new Date().getFullYear()}-${serial.split('-').pop()}`,
      projectTitle: '',
      portOfLoading: isAgroDefault
        ? 'ميناء الإسكندرية البحري (Alexandria Port)'
        : 'المطبخ المركزي — العاشر من رمضان',
      deliveryLocation: '',
      incoterms: isAgroDefault
        ? 'FOB — تسليم على ظهر السفينة (ميناء الشحن)'
        : 'تسليم محلي (مقر العميل / المصنع)',
      carrierOrVessel: isAgroDefault
        ? 'حاوية مبردة 40 قدم (Reefer Container)'
        : 'أسطول الوطنية اللوجيستية',
      activityCategory: isAgroDefault ? 'agro' : 'catering',
      brandSector: isAgroDefault
        ? 'حصاد النيل الأخضر (Nile Green Harvest)'
        : 'الشركة الوطنية اللوجيستية',
      paymentMethod: isAgroDefault ? 'lc' : 'bank_transfer',
      status: 'draft',
      issueDate: today,
      dueDate: addDaysToIso(today, 14),
      currency: isAgroDefault ? 'USD' : 'EGP',
      accentColor: isAgroDefault ? 'nile_green' : 'maritime',
      showStatusStamp: true,
      showEnglishName: true,
      showElectronicSignature: true,
      exportDetails: {...EMPTY_EXPORT_DETAILS},
      sender: {...defaultSender},
      client: {
        name: '',
        contactPerson: '',
        taxId: '',
        email: '',
        address: '',
      },
      items: [
        {
          id: createNewId('li'),
          code: isAgroDefault ? 'NGH-CIT-01' : 'CAT-085',
          description: '',
          details: '',
          unit: isAgroDefault ? 'طن' : 'وجبة',
          quantity: 1,
          rate: 0,
        },
      ],
      discountType: 'percent',
      discountValue: 0,
      taxMode: 'exclusive',
      taxLabel: isAgroDefault ? 'ضريبة صادرات' : 'ضريبة القيمة المضافة',
      taxRate: isAgroDefault ? 0 : 14,
      notes: isAgroDefault
        ? 'شحنة تصدير زراعي — مشروع حصاد النيل الأخضر (Nile Green Harvest).'
        : 'شكراً لتعاملكم مع الشركة الوطنية اللوجيستية.',
      paymentTerms: DEFAULT_BANK_PAYMENT_TERMS,
      updatedAt: new Date().toISOString(),
    };

    setInvoices((prev) => [newDoc, ...prev]);
    setActiveInvoiceId(newDoc.id);
    setView('builder');
    setMobilePane('edit');
  };

  /**
   * Enforces sequential commercial promotion:
   * RFQ -> Quotation -> PO -> Invoice
   */
  const handlePromoteDocument = (sourceId: string) => {
    const source = invoices.find((i) => i.id === sourceId);
    if (!source) return;
    const currentType: DocumentType = source.docType ?? 'invoice';
    const nextType = DOCUMENT_TYPES[currentType].nextType;
    if (!nextType) return;

    const today = getTodayIso();
    const nextNumber = generateNextDocumentNumber(invoices, nextType);
    const promoted: Invoice = {
      ...source,
      id: createNewId(nextType),
      docType: nextType,
      invoiceNumber: nextNumber,
      linkedRefNumber: source.invoiceNumber,
      status: 'draft',
      issueDate: today,
      dueDate: addDaysToIso(today, 14),
      paidDate: undefined,
      exportDetails: {...EMPTY_EXPORT_DETAILS, ...(source.exportDetails ?? {})},
      items: source.items.map((item) => ({...item, id: createNewId('li')})),
      notes: `${DOCUMENT_TYPES[nextType].labelAr} صادر بناءً على المستند المرجعي (${source.invoiceNumber}).`,
      updatedAt: new Date().toISOString(),
    };

    setInvoices((prev) => [promoted, ...prev]);
    setActiveInvoiceId(promoted.id);
    setView('builder');
    setMobilePane('edit');
  };

  const handleUpdateInvoice = (updated: Invoice) => {
    setInvoices((prev) =>
      prev.map((inv) => (inv.id === updated.id ? updated : inv))
    );
  };

  const handleUpdateStatus = (id: string, status: InvoiceStatus) => {
    setInvoices((prev) =>
      prev.map((inv) =>
        inv.id === id
          ? {
              ...inv,
              status,
              paidDate:
                status === 'paid'
                  ? inv.paidDate || getTodayIso()
                  : undefined,
              updatedAt: new Date().toISOString(),
            }
          : inv
      )
    );
  };

  const handleDuplicateInvoice = (id: string) => {
    const source = invoices.find((i) => i.id === id);
    if (!source) return;
    const today = getTodayIso();
    const targetType = source.docType ?? 'invoice';
    const copy: Invoice = {
      ...source,
      id: createNewId(targetType),
      docType: targetType,
      invoiceNumber: generateNextDocumentNumber(invoices, targetType),
      status: 'draft',
      issueDate: today,
      dueDate: addDaysToIso(today, 14),
      paidDate: undefined,
      exportDetails: {...EMPTY_EXPORT_DETAILS, ...(source.exportDetails ?? {})},
      items: source.items.map((item) => ({...item, id: createNewId('li')})),
      updatedAt: new Date().toISOString(),
    };
    setInvoices((prev) => [copy, ...prev]);
    setActiveInvoiceId(copy.id);
    setView('builder');
  };

  const handleDeleteInvoice = (id: string) => {
    setInvoices((prev) => {
      const remaining = prev.filter((i) => i.id !== id);
      if (id === activeInvoiceId && remaining.length > 0) {
        setActiveInvoiceId(remaining[0].id);
      }
      return remaining;
    });
  };

  return (
    <div
      dir="rtl"
      className="min-h-dvh flex flex-col bg-[#F4F7FA] text-slate-900 overflow-x-clip max-w-full"
    >
      {/* Compact Three-Zone Top Bar (Android & iPhone portrait/landscape safe) */}
      <header className="no-print sticky top-0 z-30 bg-[#0B2545] text-white border-b border-[#1D4E89] max-w-full overflow-x-hidden">
        <div className="max-w-[1440px] mx-auto px-3 sm:px-6 lg:px-8 h-12 sm:h-14 flex items-center justify-between gap-2 sm:gap-6 min-w-0">
          {/* Zone 1: Single-line brand wordmark */}
          <button
            type="button"
            onClick={() => setView('builder')}
            className="font-display text-sm sm:text-lg font-bold tracking-tight text-white whitespace-nowrap shrink-0 cursor-pointer"
          >
            الوطنية · النيل الأخضر
          </button>

          {/* Zone 2: Desktop single-line text nav links */}
          <nav
            className="hidden md:flex items-center gap-6 text-sm font-medium"
            aria-label="التنقل الرئيسي"
          >
            <button
              type="button"
              onClick={() => setView('builder')}
              className={`py-1 border-b-2 transition-colors whitespace-nowrap shrink-0 cursor-pointer ${
                view === 'builder'
                  ? 'border-sky-300 text-white'
                  : 'border-transparent text-slate-300 hover:text-white'
              }`}
            >
              إصدار المستندات
            </button>
            <button
              type="button"
              onClick={() => {
                setTrackerFilter('all');
                setView('tracker');
              }}
              className={`py-1 border-b-2 transition-colors whitespace-nowrap shrink-0 cursor-pointer ${
                view === 'tracker'
                  ? 'border-sky-300 text-white'
                  : 'border-transparent text-slate-300 hover:text-white'
              }`}
            >
              الدورة والمتابعة ({invoices.length})
            </button>
            <button
              type="button"
              onClick={() => setView('reports')}
              className={`py-1 border-b-2 transition-colors whitespace-nowrap shrink-0 cursor-pointer ${
                view === 'reports'
                  ? 'border-sky-300 text-white'
                  : 'border-transparent text-slate-300 hover:text-white'
              }`}
            >
              إعداد التقارير
            </button>
            <button
              type="button"
              onClick={() => setView('contracts')}
              className={`py-1 border-b-2 transition-colors whitespace-nowrap shrink-0 cursor-pointer ${
                view === 'contracts'
                  ? 'border-sky-300 text-white'
                  : 'border-transparent text-slate-300 hover:text-white'
              }`}
            >
              العقود والملفات
            </button>
          </nav>

          {/* Zone 3: Mobile Navigation + Google Account + Primary Action */}
          <div className="flex items-center gap-1.5 sm:gap-2 shrink-0 min-w-0">
            <select
              aria-label="التنقل السريع"
              value={view}
              onChange={(e) => setView(e.target.value as AppView)}
              className="md:hidden px-2 py-1 text-base sm:text-xs font-medium text-white bg-[#13315C] border border-[#1D4E89] rounded-lg cursor-pointer max-w-[120px]"
            >
              <option value="builder">المستندات</option>
              <option value="tracker">المتابعة ({invoices.length})</option>
              <option value="reports">التقارير</option>
              <option value="contracts">العقود</option>
            </select>

            <div className="hidden sm:flex items-center">
              {needsAuth || !googleToken ? (
                <GoogleSignInButton
                  onClick={() => {
                    void handleGoogleSignIn();
                  }}
                  loading={isSigningIn}
                  compact
                />
              ) : (
                <button
                  type="button"
                  onClick={() => {
                    void handleGoogleSignOut();
                  }}
                  title={`متصل بحساب ${googleUser?.email || 'Google'} — اضغط للخروج`}
                  className="inline-flex items-center gap-1.5 px-2.5 py-1.5 text-xs font-medium text-emerald-100 bg-[#14532D] border border-emerald-500/40 rounded-lg hover:bg-[#052E16] cursor-pointer whitespace-nowrap"
                >
                  <span className="truncate max-w-[110px]">
                    {googleUser?.displayName || 'Drive متصل'}
                  </span>
                  <LogOut className="w-3 h-3 shrink-0" aria-hidden="true" />
                </button>
              )}
            </div>

            <button
              type="button"
              onClick={() => handleCreateNewDocument('rfq')}
              className="inline-flex items-center gap-1 px-2.5 sm:px-3.5 py-1.5 sm:py-2 text-xs font-semibold text-[#0B2545] bg-sky-200 rounded-lg hover:bg-white transition-colors whitespace-nowrap shrink-0 cursor-pointer"
            >
              <Plus className="w-3.5 h-3.5 shrink-0" aria-hidden="true" />
              <span className="hidden sm:inline">طلب / مستند جديد</span>
              <span className="sm:hidden">جديد</span>
            </button>
          </div>
        </div>
      </header>

      {/* Main Content */}
      {view === 'reports' ? (
        <main className="flex-1 w-full min-w-0">
          <ReportsWorkspace
            invoices={invoices}
            sender={defaultSender}
            report={report}
            onChangeReport={setReport}
          />
        </main>
      ) : view === 'contracts' ? (
        <main className="flex-1 w-full min-w-0">
          <ContractsWorkspace
            contracts={contracts}
            activeContractId={activeContractId}
            sender={defaultSender}
            googleUser={googleUser}
            accessToken={googleToken}
            isSigningIn={isSigningIn}
            onGoogleSignIn={handleGoogleSignIn}
            onGoogleSignOut={handleGoogleSignOut}
            onSelectContract={setActiveContractId}
            onCreateContract={(newDoc) => {
              setContracts((prev) => [newDoc, ...prev]);
              setActiveContractId(newDoc.id);
            }}
            onUpdateContract={(updated) =>
              setContracts((prev) =>
                prev.map((c) => (c.id === updated.id ? updated : c))
              )
            }
            onDeleteContract={(id) =>
              setContracts((prev) => {
                const remaining = prev.filter((c) => c.id !== id);
                if (id === activeContractId && remaining.length > 0) {
                  setActiveContractId(remaining[0].id);
                }
                return remaining;
              })
            }
          />
        </main>
      ) : view === 'tracker' || !activeInvoice ? (
        <main className="flex-1 w-full min-w-0">
          <InvoiceTracker
            invoices={invoices}
            activeFilter={trackerFilter}
            onFilterChange={setTrackerFilter}
            onOpenInvoice={(id) => {
              setActiveInvoiceId(id);
              setView('builder');
              setMobilePane('edit');
            }}
            onPromoteDocument={handlePromoteDocument}
            onUpdateStatus={handleUpdateStatus}
            onDuplicateInvoice={handleDuplicateInvoice}
            onDeleteInvoice={handleDeleteInvoice}
            onCreateNew={handleCreateNewDocument}
          />
        </main>
      ) : (
        <main className="flex-1 max-w-[1440px] w-full mx-auto min-w-0">
          {/* Mobile Edit / Preview Switch (non-sticky so landscape never clips) */}
          <div className="no-print lg:hidden px-3 sm:px-4 pt-3 flex items-center justify-between gap-2">
            <div className="inline-flex p-1 bg-slate-200/70 rounded-lg w-full">
              <button
                type="button"
                onClick={() => setMobilePane('edit')}
                className={`flex-1 inline-flex items-center justify-center gap-1.5 py-2 text-xs font-medium rounded-md transition-colors cursor-pointer ${
                  mobilePane === 'edit'
                    ? 'bg-white text-[#0B2545] shadow-xs'
                    : 'text-slate-600'
                }`}
              >
                <PenLine className="w-3.5 h-3.5" />
                <span>تعديل البيانات</span>
              </button>
              <button
                type="button"
                onClick={() => setMobilePane('preview')}
                className={`flex-1 inline-flex items-center justify-center gap-1.5 py-2 text-xs font-medium rounded-md transition-colors cursor-pointer ${
                  mobilePane === 'preview'
                    ? 'bg-white text-[#0B2545] shadow-xs'
                    : 'text-slate-600'
                }`}
              >
                <Eye className="w-3.5 h-3.5" />
                <span>المعاينة والطباعة</span>
              </button>
            </div>
          </div>

          <div className="grid grid-cols-1 lg:grid-cols-12 min-w-0">
            {/* Editor Pane */}
            <div
              className={`no-print lg:col-span-5 xl:col-span-5 bg-white lg:border-l border-slate-200 px-3 sm:px-6 lg:px-8 py-5 sm:py-6 min-w-0 ${
                mobilePane === 'edit' ? 'block' : 'hidden lg:block'
              }`}
            >
              {/* Quick Document Selector + Stage Quick-Create Bar */}
              <div className="pb-5 mb-5 border-b border-slate-200 space-y-3 min-w-0">
                <div className="min-w-0">
                  <label
                    htmlFor="active-invoice-select"
                    className="block text-[11px] font-medium text-slate-500 mb-1"
                  >
                    المستند قيد التحرير (RFQ / عرض سعر / PO / فاتورة)
                  </label>
                  <select
                    id="active-invoice-select"
                    value={activeInvoice.id}
                    onChange={(e) => setActiveInvoiceId(e.target.value)}
                    className="w-full max-w-full px-2.5 py-1.5 text-base lg:text-sm font-medium text-slate-900 bg-slate-50 border border-slate-200 rounded-lg focus:outline-none focus:border-[#0B2545] cursor-pointer"
                  >
                    {invoices.map((inv) => {
                      const prefix = DOCUMENT_TYPES[inv.docType ?? 'invoice'].prefix;
                      return (
                        <option key={inv.id} value={inv.id}>
                          [{prefix}] {inv.invoiceNumber || 'بدون رقم'} —{' '}
                          {inv.client.name || 'بدون عميل'} (
                          {STATUS_LABEL_AR[inv.status]})
                        </option>
                      );
                    })}
                  </select>
                </div>

                <div className="flex flex-wrap items-center gap-1.5">
                  <span className="text-[11px] font-medium text-slate-500 ml-1">
                    إنشاء متسلسل (01+):
                  </span>
                  {(
                    [
                      {type: 'rfq', label: '+ طلب عرض سعر'},
                      {type: 'quote', label: '+ عرض سعر'},
                      {type: 'po', label: '+ أمر توريد PO'},
                      {type: 'invoice', label: '+ فاتورة'},
                    ] as Array<{type: DocumentType; label: string}>
                  ).map((btn) => (
                    <button
                      key={btn.type}
                      type="button"
                      onClick={() => handleCreateNewDocument(btn.type)}
                      className="px-2 py-1 text-[11px] font-medium text-[#0B2545] bg-[#EFF4F9] border border-[#1D4E89]/25 rounded-md hover:bg-sky-100 transition-colors cursor-pointer whitespace-nowrap"
                    >
                      {btn.label}
                    </button>
                  ))}
                </div>
              </div>

              <InvoiceEditor
                invoice={activeInvoice}
                allDocuments={invoices}
                savedClients={savedClients}
                googleUser={googleUser}
                accessToken={googleToken}
                isSigningIn={isSigningIn}
                onGoogleSignIn={handleGoogleSignIn}
                onGoogleSignOut={handleGoogleSignOut}
                onChange={handleUpdateInvoice}
                onPromoteDocument={handlePromoteDocument}
                onSaveSenderDefaults={(sender) => setDefaultSender({...sender})}
              />
            </div>

            {/* Live Print-Ready Preview Pane (sticky height strictly on lg desktop so mobile portrait/landscape never clips) */}
            <div
              className={`print-only-container lg:col-span-7 xl:col-span-7 px-3 sm:px-6 lg:px-8 py-5 sm:py-6 lg:sticky lg:top-14 lg:h-[calc(100dvh-3.5rem)] min-w-0 max-w-full ${
                mobilePane === 'preview' ? 'block' : 'hidden lg:block'
              }`}
            >
              <InvoicePreview
                invoice={activeInvoice}
                accessToken={googleToken}
                onGoogleSignIn={handleGoogleSignIn}
                onAttachDriveFile={(file) =>
                  handleUpdateInvoice({
                    ...activeInvoice,
                    driveAttachments: [
                      ...(activeInvoice.driveAttachments ?? []),
                      file,
                    ],
                    updatedAt: new Date().toISOString(),
                  })
                }
                onPromoteDocument={handlePromoteDocument}
                onUpdateAppearance={(patch) =>
                  handleUpdateInvoice({
                    ...activeInvoice,
                    ...patch,
                    updatedAt: new Date().toISOString(),
                  })
                }
              />
            </div>
          </div>
        </main>
      )}
    </div>
  );
}
