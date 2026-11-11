/**
 * HirrApp Referral Ecosystem — Shared Localization, Formatting & Accessibility Engine
 * Module 81: Responsive Accessibility, Localization & Consistent Referral Experience
 *
 * Supports ES Modules for testing and direct browser script usage via window.ReferralI18n
 */

const DICTIONARIES = {
    en: {
        common: {
            app_title: "HirrApp Recruitment Platform",
            loading: "Loading...",
            saving: "Saving...",
            error_occurred: "An error occurred. Please try again.",
            refresh: "Refresh",
            close: "Close dialog",
            cancel: "Cancel",
            confirm: "Confirm",
            save: "Save",
            search_placeholder: "Search...",
            filter_by_status: "Filter by status",
            clear_filters: "Clear filters",
            actions: "Actions",
            details: "Details",
            status: "Status",
            view_details: "View Details",
            copy_link: "Copy link",
            link_copied: "Link copied to clipboard!",
            page: "Page",
            previous: "Previous",
            next: "Next",
            no_records: "No records found.",
            empty_state: "No data available at this time.",
            credits_unit: "HC",
            credits_label: "Hirr Credits",
            non_monetary_notice: "Hirr Credits are virtual platform units for feature entitlements and redemption. They have no cash surrender value and cannot be withdrawn as fiat currency.",
            select_language: "Select language"
        },
        candidate: {
            dashboard_title: "Referral Center & Rewards",
            dashboard_subtitle: "Refer top talent to earn Hirr Credits and unlock platform entitlements.",
            available_balance: "Available Balance",
            pending_rewards: "Pending Rewards",
            total_earned: "Total Credits Earned",
            active_referrals: "Active Referrals",
            my_referrals: "My Referrals",
            campaign_discovery: "Discover Referral Campaigns",
            create_referral: "Refer a Candidate",
            timeline_title: "Candidate Progress Timeline",
            step_submitted: "Referral Submitted",
            step_screening: "Under Review",
            step_interview: "Interviewing",
            step_offered: "Offer Extended",
            step_hired: "Candidate Hired",
            credits_awarded: "{credits} HC Awarded",
            wallet_title: "Hirr Credits Wallet",
            wallet_subtitle: "Track credit awards, obligations, and transaction history.",
            redemption_title: "Credit Redemption Center",
            redemption_subtitle: "Redeem your available Hirr Credits for subscriptions, recruiter add-ons, and candidate intelligence tools.",
            redeem_now: "Redeem Credits",
            insufficient_balance: "Insufficient balance for this redemption option."
        },
        recruiter: {
            workspace_title: "Recruiter Referral Workspace",
            campaigns_tab: "Campaigns",
            pipeline_tab: "Pipeline Monitoring",
            analytics_tab: "Budget & Analytics",
            create_campaign: "Create Campaign",
            edit_campaign: "Edit Campaign",
            campaign_name: "Campaign Name",
            allocated_budget: "Allocated Budget",
            available_budget: "Available Budget",
            reserved_obligations: "Reserved Obligations",
            issued_rewards: "Issued Rewards",
            bounty_terms: "Bounty Terms",
            pipeline_title: "Referral Candidate Pipeline",
            pipeline_subtitle: "Track referee progression, milestone qualifications, and fraud checks across campaigns.",
            all_stages: "All Stages",
            candidate_details: "Candidate Details",
            stage_update: "Update Pipeline Stage",
            fraud_check_passed: "Integrity Verified",
            fraud_check_flagged: "Under Review",
            budget_analytics_title: "Referral Budget & Bounty Analytics",
            budget_analytics_subtitle: "Company-level referral budget allocation, credit burn rate, and campaign ROI.",
            compare_campaigns: "Compare Campaigns",
            funnel_title: "Recruitment Progression Funnel"
        },
        company: {
            funding_title: "Referral Program Budget Allocation",
            funding_subtitle: "Fund company referral credit pools and configure reward policies.",
            deposit_credits: "Allocate Credits to Referral Pool",
            current_reserve: "Current Program Reserve"
        }
    },
    es: {
        common: {
            app_title: "Plataforma de Contratación HirrApp",
            loading: "Cargando...",
            saving: "Guardando...",
            error_occurred: "Ocurrió un error. Por favor inténtelo de nuevo.",
            refresh: "Actualizar",
            close: "Cerrar diálogo",
            cancel: "Cancelar",
            confirm: "Confirmar",
            save: "Guardar",
            search_placeholder: "Buscar...",
            filter_by_status: "Filtrar por estado",
            clear_filters: "Limpiar filtros",
            actions: "Acciones",
            details: "Detalles",
            status: "Estado",
            view_details: "Ver detalles",
            copy_link: "Copiar enlace",
            link_copied: "¡Enlace copiado al portapapeles!",
            page: "Página",
            previous: "Anterior",
            next: "Siguiente",
            no_records: "No se encontraron registros.",
            empty_state: "No hay datos disponibles en este momento.",
            credits_unit: "HC",
            credits_label: "Créditos Hirr",
            non_monetary_notice: "Los Créditos Hirr son unidades virtuales de plataforma para beneficios y canjes. No tienen valor monetario y no pueden retirarse como moneda fiduciaria.",
            select_language: "Seleccionar idioma"
        },
        candidate: {
            dashboard_title: "Centro de Referencias y Recompensas",
            dashboard_subtitle: "Refiera talento para ganar Créditos Hirr y desbloquear beneficios en la plataforma.",
            available_balance: "Saldo Disponible",
            pending_rewards: "Recompensas Pendientes",
            total_earned: "Total de Créditos Ganados",
            active_referrals: "Referencias Activas",
            my_referrals: "Mis Referencias",
            campaign_discovery: "Descubrir Campañas de Referencia",
            create_referral: "Referir un Candidato",
            timeline_title: "Cronología de Progreso del Candidato",
            step_submitted: "Referencia Enviada",
            step_screening: "En Revisión",
            step_interview: "En Entrevista",
            step_offered: "Oferta Extendida",
            step_hired: "Candidato Contratado",
            credits_awarded: "{credits} HC Otorgados",
            wallet_title: "Billetera de Créditos Hirr",
            wallet_subtitle: "Supervise premios de créditos, obligaciones e historial de transacciones.",
            redemption_title: "Centro de Canje de Créditos",
            redemption_subtitle: "Canjee sus Créditos Hirr disponibles por suscripciones, complementos de reclutador y herramientas de inteligencia.",
            redeem_now: "Canjear Créditos",
            insufficient_balance: "Saldo insuficiente para esta opción de canje."
        },
        recruiter: {
            workspace_title: "Espacio de Referencias del Reclutador",
            campaigns_tab: "Campañas",
            pipeline_tab: "Monitoreo del Embudo",
            analytics_tab: "Presupuesto y Análisis",
            create_campaign: "Crear Campaña",
            edit_campaign: "Editar Campaña",
            campaign_name: "Nombre de la Campaña",
            allocated_budget: "Presupuesto Asignado",
            available_budget: "Presupuesto Disponible",
            reserved_obligations: "Obligaciones Reservadas",
            issued_rewards: "Recompensas Emitidas",
            bounty_terms: "Términos de Recompensa",
            pipeline_title: "Embudo de Candidatos Referidos",
            pipeline_subtitle: "Rastree el progreso de los recomendados, calificaciones y controles de integridad.",
            all_stages: "Todas las Etapas",
            candidate_details: "Detalles del Candidato",
            stage_update: "Actualizar Etapa del Embudo",
            fraud_check_passed: "Integridad Verificada",
            fraud_check_flagged: "En Revisión",
            budget_analytics_title: "Análisis de Presupuesto y Recompensas",
            budget_analytics_subtitle: "Asignación de presupuesto de referencia de la empresa, tasa de consumo y ROI.",
            compare_campaigns: "Comparar Campañas",
            funnel_title: "Embudo de Progresión de Reclutamiento"
        },
        company: {
            funding_title: "Asignación de Presupuesto de Referencias",
            funding_subtitle: "Fondear fondos de créditos de referencia y configurar políticas de recompensa.",
            deposit_credits: "Asignar Créditos al Fondo",
            current_reserve: "Reserva Actual del Programa"
        }
    },
    hi: {
        common: {
            app_title: "HirrApp भर्ती मंच",
            loading: "लोड हो रहा है...",
            saving: "सहेजा जा रहा है...",
            error_occurred: "एक त्रुटि हुई। कृपया पुनः प्रयास करें।",
            refresh: "रीफ्रेश करें",
            close: "संवाद बंद करें",
            cancel: "रद्द करें",
            confirm: "पुष्टि करें",
            save: "सहेजें",
            search_placeholder: "खोजें...",
            filter_by_status: "स्थिति के अनुसार फ़िल्टर करें",
            clear_filters: "फ़िल्टर हटाएं",
            actions: "कार्रवाई",
            details: "विवरण",
            status: "स्थिति",
            view_details: "विवरण देखें",
            copy_link: "लिंक कॉपी करें",
            link_copied: "लिंक क्लिपबोर्ड पर कॉपी हो गया!",
            page: "पृष्ठ",
            previous: "पिछला",
            next: "अगला",
            no_records: "कोई रिकॉर्ड नहीं मिला।",
            empty_state: "वर्तमान में कोई डेटा उपलब्ध नहीं है।",
            credits_unit: "HC",
            credits_label: "Hirr क्रेडिट्स",
            non_monetary_notice: "Hirr क्रेडिट्स प्लेटफ़ॉर्म पर सुविधाओं के लिए आभासी इकाइयाँ हैं। इनका कोई नकद मूल्य नहीं है और इन्हें बैंक में नहीं निकाला जा सकता।",
            select_language: "भाषा चुनें"
        },
        candidate: {
            dashboard_title: "रेफ़रल केंद्र एवं पुरस्कार",
            dashboard_subtitle: "प्रतिभाशाली उम्मीदवारों को रेफ़र करें, Hirr क्रेडिट्स कमाएँ और लाभ अनलॉक करें।",
            available_balance: "उपलब्ध शेष",
            pending_rewards: "लंबित पुरस्कार",
            total_earned: "कुल अर्जित क्रेडिट्स",
            active_referrals: "सक्रिय रेफ़रल",
            my_referrals: "मेरे रेफ़रल",
            campaign_discovery: "रेफ़रल अभियान खोजें",
            create_referral: "उम्मीदवार रेफ़र करें",
            timeline_title: "उम्मीदवार प्रगति समयरेखा",
            step_submitted: "रेफ़रल प्रस्तुत",
            step_screening: "समीक्षाधीन",
            step_interview: "साक्षात्कार",
            step_offered: "प्रस्तावित",
            step_hired: "चयनित",
            credits_awarded: "{credits} HC पुरस्कृत",
            wallet_title: "Hirr क्रेडिट्स वॉलेट",
            wallet_subtitle: "क्रेडिट पुरस्कारों और लेन-देन इतिहास पर नज़र रखें।",
            redemption_title: "क्रेडिट मोचन केंद्र",
            redemption_subtitle: "सदस्यता और भर्ती उपकरणों के लिए अपने उपलब्ध Hirr क्रेडिट्स को भुनाएँ।",
            redeem_now: "क्रेडिट भुनाएँ",
            insufficient_balance: "इस मोचन विकल्प के लिए अपर्याप्त क्रेडिट शेष।"
        },
        recruiter: {
            workspace_title: "रिक्रूटर रेफ़रल कार्यक्षेत्र",
            campaigns_tab: "अभियान",
            pipeline_tab: "पाइपलाइन निगरानी",
            analytics_tab: "बजट एवं विश्लेषण",
            create_campaign: "अभियान बनाएँ",
            edit_campaign: "अभियान संपादित करें",
            campaign_name: "अभियान का नाम",
            allocated_budget: "आवंटित बजट",
            available_budget: "उपलब्ध बजट",
            reserved_obligations: "आरक्षित दायित्व",
            issued_rewards: "जारी किए गए पुरस्कार",
            bounty_terms: "इनाम की शर्तें",
            pipeline_title: "रेफ़रल उम्मीदवार पाइपलाइन",
            pipeline_subtitle: "उम्मीदवार प्रगति, मील के पत्थर और धोखाधड़ी जांच की निगरानी करें।",
            all_stages: "सभी चरण",
            candidate_details: "उम्मीदवार विवरण",
            stage_update: "पाइपलाइन चरण अद्यतन करें",
            fraud_check_passed: "सत्यापित",
            fraud_check_flagged: "समीक्षाधीन",
            budget_analytics_title: "रेफ़रल बजट और विश्लेषण",
            budget_analytics_subtitle: "कंपनी रेफ़रल बजट आवंटन, क्रेडिट उपयोग दर और अभियान आरओआई।",
            compare_campaigns: "अभियानों की तुलना करें",
            funnel_title: "भर्ती प्रगति फ़नल"
        },
        company: {
            funding_title: "रेफ़रल कार्यक्रम बजट आवंटन",
            funding_subtitle: "रेफ़रल क्रेडिट फंड प्रदान करें और पुरस्कार नीतियां कॉन्फ़िगर करें।",
            deposit_credits: "क्रेडिट पूल में जोड़ें",
            current_reserve: "वर्तमान कार्यक्रम आरक्षित"
        }
    },
    te: {
        common: {
            app_title: "HirrApp రిక్రూట్‌మెంట్ ప్లాట్‌ఫారమ్",
            loading: "లోడ్ అవుతోంది...",
            saving: "భద్రపరుస్తోంది...",
            error_occurred: "లోపం సంభవించింది. దయచేసి మళ్లీ ప్రయత్నించండి.",
            refresh: "రిఫ్రెష్ చేయండి",
            close: "డైలాగ్ మూసివేయి",
            cancel: "రద్దు చేయి",
            confirm: "ధృవీకరించు",
            save: "భద్రపరుచు",
            search_placeholder: "శోధించండి...",
            filter_by_status: "స్థితి ఆధారంగా ఫిల్టర్ చేయండి",
            clear_filters: "ఫిల్టర్లను క్లియర్ చేయండి",
            actions: "చర్యలు",
            details: "వివరాలు",
            status: "స్థితి",
            view_details: "వివరాలు చూడండి",
            copy_link: "లింక్ కాపీ చేయండి",
            link_copied: "లింక్ క్లిప్‌బోర్డ్‌కి కాపీ చేయబడింది!",
            page: "పేజీ",
            previous: "మునుపటి",
            next: "తదుపరి",
            no_records: "ఎటువంటి రికార్డులు కనుగొనబడలేదు.",
            empty_state: "ప్రస్తుతానికి సమాచారం అందుబాటులో లేదు.",
            credits_unit: "HC",
            credits_label: "Hirr క్రెడిట్స్",
            non_monetary_notice: "Hirr క్రెడిట్స్ ప్లాట్‌ఫారమ్ ప్రయోజనాల కోసం వర్చువల్ యూనిట్లు. వీటికి నగదు విలువ లేదు మరియు బ్యాంక్‌కు ఉపసంహరించుకోలేరు.",
            select_language: "భాషను ఎంచుకోండి"
        },
        candidate: {
            dashboard_title: "రిఫరల్ కేంద్రం & రివార్డులు",
            dashboard_subtitle: "ప్రతిభను రిఫర్ చేయండి, Hirr క్రెడిట్స్ సంపాదించండి మరియు ప్లాట్‌ఫారమ్ ప్రయోజనాలను అన్‌లాక్ చేయండి.",
            available_balance: "అందుబాటులో ఉన్న బ్యాలెన్స్",
            pending_rewards: "పెండింగ్ రివార్డులు",
            total_earned: "మొత్తం సంపాదించిన క్రెడిట్స్",
            active_referrals: "యాక్టివ్ రిఫరల్స్",
            my_referrals: "నా రిఫరల్స్",
            campaign_discovery: "రిఫరల్ ప్రచారాలను కనుగొనండి",
            create_referral: "అభ్యర్థిని రిఫర్ చేయండి",
            timeline_title: "అభ్యర్థి పురోగతి కాలక్రమం",
            step_submitted: "రిఫరల్ సమర్పించబడింది",
            step_screening: "సమీక్షలో ఉంది",
            step_interview: "ఇంటర్వ్యూ దశ",
            step_offered: "ఆఫర్ అందించబడింది",
            step_hired: "అభ్యర్థి ఎంపికయ్యారు",
            credits_awarded: "{credits} HC అందించబడ్డాయి",
            wallet_title: "Hirr క్రెడిట్స్ వాలెట్",
            wallet_subtitle: "క్రెడిట్ బహుమతులు, లావాదేవీల చరిత్రను ట్రాక్ చేయండి.",
            redemption_title: "క్రెడిట్ రీడిెంప్షన్ కేంద్రం",
            redemption_subtitle: "సబ్‌స్క్రిప్షన్‌లు మరియు రిక్రూటర్‌ సాధనాల కోసం మీ Hirr క్రెడిట్‌లను రీడీమ్ చేసుకోండి.",
            redeem_now: "క్రెడిట్స్ రీడీమ్ చేయండి",
            insufficient_balance: "ఈ రీడిెంప్షన్ ఎంపిక కోసం సరిపడా క్రెడిట్ బ్యాలెన్స్ లేదు."
        },
        recruiter: {
            workspace_title: "రిక్రూటర్ రిఫరల్ వర్క్‌స్పేస్",
            campaigns_tab: "ప్రచారాలు",
            pipeline_tab: "పైప్‌లైన్ పర్యవేక్షణ",
            analytics_tab: "బడ్జెట్ & విశ్లేషణ",
            create_campaign: "ప్రచారాన్ని సృష్టించండి",
            edit_campaign: "ప్రచారాన్ని సవరించండి",
            campaign_name: "ప్రచారం పేరు",
            allocated_budget: "కేటాయించిన బడ్జెట్",
            available_budget: "అందుబాటులో ఉన్న బడ్జెట్",
            reserved_obligations: "రిజర్వ్ చేయబడిన బాధ్యతలు",
            issued_rewards: "జారీ చేయబడిన రివార్డులు",
            bounty_terms: "రివార్డ్ నిబంధనలు",
            pipeline_title: "రిఫరల్ అభ్యర్థి పైప్‌లైన్",
            pipeline_subtitle: "అభ్యర్థి పురోగతి, అర్హతలు మరియు భద్రతా తనిఖీలను ట్రాక్ చేయండి.",
            all_stages: "అన్ని దశలు",
            candidate_details: "అభ్యర్థి వివరాలు",
            stage_update: "పైప్‌లైన్ దశను నవీకరించండి",
            fraud_check_passed: "ధృవీకరించబడింది",
            fraud_check_flagged: "సమీక్షలో ఉంది",
            budget_analytics_title: "రిఫరల్ బడ్జెట్ మరియు విశ్లేషణ",
            budget_analytics_subtitle: "కంపెనీ రిఫరల్ బడ్జెట్ కేటాయింపు, క్రెడిట్ వినియోగం మరియు ROI.",
            compare_campaigns: "ప్రచారాలను సరిపోల్చండి",
            funnel_title: "నియామక పురోగతి ఫన్నెల్"
        },
        company: {
            funding_title: "రిఫరల్ బడ్జెట్ కేటాయింపు",
            funding_subtitle: "రిఫరల్ క్రెడిట్ పూల్ నిధులు మరియు విధానాలను కాన్ఫిగర్ చేయండి.",
            deposit_credits: "క్రెడిట్స్ కేటాయించండి",
            current_reserve: "ప్రస్తుత నిల్వ"
        }
    }
};

const STORAGE_KEY = "hyrr_referral_locale";
const DEFAULT_LOCALE = "en";
const SUPPORTED_LOCALES = ["en", "es", "hi", "te"];

class ReferralI18nEngine {
    constructor() {
        this.currentLocale = this._resolveInitialLocale();
        this.dictionaries = DICTIONARIES;
    }

    _resolveInitialLocale() {
        try {
            if (typeof window !== "undefined" && window.localStorage) {
                const stored = window.localStorage.getItem(STORAGE_KEY);
                if (stored && SUPPORTED_LOCALES.includes(stored)) {
                    return stored;
                }
            }
            if (typeof navigator !== "undefined" && navigator.language) {
                const navLang = navigator.language.split("-")[0];
                if (SUPPORTED_LOCALES.includes(navLang)) {
                    return navLang;
                }
            }
        } catch {
            // Ignore storage / navigator failures
        }
        return DEFAULT_LOCALE;
    }

    getLocale() {
        return this.currentLocale;
    }

    getSupportedLocales() {
        return [...SUPPORTED_LOCALES];
    }

    setLocale(locale) {
        if (!SUPPORTED_LOCALES.includes(locale)) {
            console.warn(`[ReferralI18n] Unsupported locale: ${locale}. Falling back to ${DEFAULT_LOCALE}`);
            locale = DEFAULT_LOCALE;
        }
        this.currentLocale = locale;
        try {
            if (typeof window !== "undefined" && window.localStorage) {
                window.localStorage.setItem(STORAGE_KEY, locale);
            }
            if (typeof document !== "undefined" && document.documentElement) {
                document.documentElement.lang = locale;
            }
        } catch {
            // Ignore local storage errors
        }

        if (typeof window !== "undefined") {
            const event = new CustomEvent("referral-locale-changed", { detail: { locale } });
            window.dispatchEvent(event);
            this.translatePage();
        }
    }

    /**
     * Translates a dotted path key (e.g. 'candidate.available_balance')
     * with parameter interpolation and fallback to English.
     */
    t(key, params = {}) {
        if (!key || typeof key !== "string") return "";

        let val = this._lookupKey(this.currentLocale, key);
        if (val === undefined && this.currentLocale !== DEFAULT_LOCALE) {
            val = this._lookupKey(DEFAULT_LOCALE, key);
        }

        if (val === undefined) {
            return key; // return key as safe fallback
        }

        if (typeof val === "string" && params && typeof params === "object") {
            return val.replace(/\{(\w+)\}/g, (match, paramName) => {
                return params[paramName] !== undefined ? String(params[paramName]) : match;
            });
        }

        return val;
    }

    _lookupKey(locale, keyPath) {
        const dict = this.dictionaries[locale];
        if (!dict) return undefined;
        const parts = keyPath.split(".");
        let current = dict;
        for (const part of parts) {
            if (current && typeof current === "object" && part in current) {
                current = current[part];
            } else {
                return undefined;
            }
        }
        return current;
    }

    /**
     * Formats a date using Intl.DateTimeFormat
     */
    formatDate(dateInput, options = { dateStyle: "medium" }) {
        if (!dateInput) return "—";
        const d = dateInput instanceof Date ? dateInput : new Date(dateInput);
        if (isNaN(d.getTime())) return "—";
        try {
            return new Intl.DateTimeFormat(this.currentLocale, options).format(d);
        } catch {
            return d.toLocaleDateString();
        }
    }

    /**
     * Formats a number using Intl.NumberFormat
     */
    formatNumber(numberInput, options = {}) {
        const num = Number(numberInput);
        if (isNaN(num)) return "0";
        try {
            return new Intl.NumberFormat(this.currentLocale, options).format(num);
        } catch {
            return num.toLocaleString();
        }
    }

    /**
     * Formats percentage
     */
    formatPercent(decimalInput, decimals = 1) {
        const num = Number(decimalInput);
        if (isNaN(num)) return "0.0%";
        try {
            return new Intl.NumberFormat(this.currentLocale, {
                style: "percent",
                minimumFractionDigits: decimals,
                maximumFractionDigits: decimals
            }).format(num);
        } catch {
            return (num * 100).toFixed(decimals) + "%";
        }
    }

    /**
     * Formats credits strictly with 'HC' or 'Hirr Credits'.
     * Invariant: Never format with currency signs ($, ₹, €, £).
     */
    formatHirrCredits(amount, displayUnit = "HC") {
        const num = Number(amount);
        const safeNum = isNaN(num) ? 0 : num;
        const formattedNumber = this.formatNumber(safeNum, {
            minimumFractionDigits: 0,
            maximumFractionDigits: 2
        });
        return `${formattedNumber} ${displayUnit}`;
    }

    /**
     * Scans DOM elements with [data-i18n], [data-i18n-attr], [data-i18n-aria]
     */
    translatePage(rootElement = null) {
        if (typeof document === "undefined") return;
        const root = rootElement || document;

        // 1. Text Content
        const textElements = root.querySelectorAll("[data-i18n]");
        textElements.forEach(el => {
            const key = el.getAttribute("data-i18n");
            if (key) {
                el.textContent = this.t(key);
            }
        });

        // 2. Attributes (e.g. placeholder:common.search_placeholder,title:common.refresh)
        const attrElements = root.querySelectorAll("[data-i18n-attr]");
        attrElements.forEach(el => {
            const attrSpec = el.getAttribute("data-i18n-attr");
            if (attrSpec) {
                const pairs = attrSpec.split(";");
                pairs.forEach(pair => {
                    const [attrName, key] = pair.split(":").map(s => s.trim());
                    if (attrName && key) {
                        el.setAttribute(attrName, this.t(key));
                    }
                });
            }
        });

        // 3. ARIA attributes (e.g. label:common.close)
        const ariaElements = root.querySelectorAll("[data-i18n-aria]");
        ariaElements.forEach(el => {
            const ariaSpec = el.getAttribute("data-i18n-aria");
            if (ariaSpec) {
                const pairs = ariaSpec.split(";");
                pairs.forEach(pair => {
                    const [ariaType, key] = pair.split(":").map(s => s.trim());
                    if (ariaType && key) {
                        el.setAttribute(`aria-${ariaType}`, this.t(key));
                    }
                });
            }
        });
    }

    /**
     * Accessibility: Focus trapping for modals and slide-overs (WCAG 2.2 AA)
     */
    trapFocus(containerElement, onEscapeCallback = null) {
        if (!containerElement) return () => {};

        const focusableSelector = 'button, [href], input, select, textarea, [tabindex]:not([tabindex="-1"])';
        const previousActiveElement = typeof document !== "undefined" ? document.activeElement : null;

        containerElement.setAttribute("aria-modal", "true");
        if (!containerElement.hasAttribute("role")) {
            containerElement.setAttribute("role", "dialog");
        }

        const handleKeydown = (e) => {
            if (e.key === "Escape" || e.keyCode === 27) {
                if (typeof onEscapeCallback === "function") {
                    e.preventDefault();
                    onEscapeCallback();
                }
                return;
            }

            if (e.key === "Tab" || e.keyCode === 9) {
                const focusables = Array.from(containerElement.querySelectorAll(focusableSelector))
                    .filter(el => !el.disabled && el.offsetParent !== null);
                if (focusables.length === 0) return;

                const first = focusables[0];
                const last = focusables[focusables.length - 1];

                if (e.shiftKey) {
                    if (document.activeElement === first) {
                        e.preventDefault();
                        last.focus();
                    }
                } else {
                    if (document.activeElement === last) {
                        e.preventDefault();
                        first.focus();
                    }
                }
            }
        };

        containerElement.addEventListener("keydown", handleKeydown);

        // Auto-focus first focusable element
        setTimeout(() => {
            const firstFocusable = containerElement.querySelector(focusableSelector);
            if (firstFocusable) {
                firstFocusable.focus();
            }
        }, 50);

        // Return cleanup / untrap function
        return function untrap() {
            containerElement.removeEventListener("keydown", handleKeydown);
            if (previousActiveElement && typeof previousActiveElement.focus === "function") {
                previousActiveElement.focus();
            }
        };
    }

    /**
     * Accessibility: Announces a message to screen readers via a live region
     */
    announceLive(message, politeness = "polite") {
        if (typeof document === "undefined") return;
        let liveRegion = document.getElementById("ref-global-live-region");
        if (!liveRegion) {
            liveRegion = document.createElement("div");
            liveRegion.id = "ref-global-live-region";
            liveRegion.className = "ref-live-region";
            liveRegion.setAttribute("aria-live", politeness);
            liveRegion.setAttribute("aria-atomic", "true");
            document.body.appendChild(liveRegion);
        }
        liveRegion.textContent = "";
        setTimeout(() => {
            liveRegion.textContent = message;
        }, 50);
    }

    /**
     * Helper to render language selector HTML
     */
    renderLocaleSwitcher() {
        const current = this.getLocale();
        const options = [
            { code: "en", label: "English" },
            { code: "es", label: "Español" },
            { code: "hi", label: "हिन्दी" },
            { code: "te", label: "తెలుగు" }
        ].map(opt => `<option value="${opt.code}" ${opt.code === current ? "selected" : ""}>${opt.label}</option>`).join("");

        return `
            <div class="ref-locale-switcher">
                <label for="ref-language-select" class="ref-sr-only" data-i18n="common.select_language">${this.t("common.select_language")}</label>
                <select id="ref-language-select" class="ref-locale-select" aria-label="Select language" onchange="window.ReferralI18n.setLocale(this.value)">
                    ${options}
                </select>
            </div>
        `;
    }
}

// Singleton instantiation
const referralI18n = new ReferralI18nEngine();

if (typeof window !== "undefined") {
    window.ReferralI18n = referralI18n;
    // Auto-translate on DOMContentLoaded
    if (document.readyState === "loading") {
        document.addEventListener("DOMContentLoaded", () => referralI18n.translatePage());
    } else {
        referralI18n.translatePage();
    }
}

// Module export for Node.js / ES module testing
export { referralI18n, ReferralI18nEngine, DICTIONARIES };

