/**
 * Global Theme Manager for HirrApp (Light / Dark / Device System Mode)
 */

export const themeManager = {
    init() {
        const savedMode = localStorage.getItem('hyrr_theme_mode') || 'off';
        this.applyTheme(savedMode);

        // Listen for OS system theme changes if mode is 'system' / 'device'
        if (window.matchMedia) {
            window.matchMedia('(prefers-color-scheme: dark)').addEventListener('change', () => {
                const currentMode = localStorage.getItem('hyrr_theme_mode') || 'off';
                if (currentMode === 'system' || currentMode === 'device') {
                    this.applyTheme('system');
                }
            });
        }
    },

    applyTheme(mode) {
        const root = document.documentElement;
        const body = document.body;

        if (mode === 'on') {
            root.classList.add('dark-theme');
            root.setAttribute('data-theme', 'dark');
            if (body) body.classList.add('dark-theme');
        } else if (mode === 'off') {
            root.classList.remove('dark-theme');
            root.setAttribute('data-theme', 'light');
            if (body) body.classList.remove('dark-theme');
        } else if (mode === 'system' || mode === 'device') {
            const prefersDark = window.matchMedia && window.matchMedia('(prefers-color-scheme: dark)').matches;
            if (prefersDark) {
                root.classList.add('dark-theme');
                root.setAttribute('data-theme', 'dark');
                if (body) body.classList.add('dark-theme');
            } else {
                root.classList.remove('dark-theme');
                root.setAttribute('data-theme', 'light');
                if (body) body.classList.remove('dark-theme');
            }
        }
    },

    setTheme(mode) {
        localStorage.setItem('hyrr_theme_mode', mode);
        this.applyTheme(mode);
    },

    getTheme() {
        return localStorage.getItem('hyrr_theme_mode') || 'off';
    }
};

// Auto-run on script parse
themeManager.init();
