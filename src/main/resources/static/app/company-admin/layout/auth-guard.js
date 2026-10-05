// Synchronous Auth Guard Helper
(function checkAuth() {
    try {
        const token = localStorage.getItem('hyrr_access_token') || 
                      localStorage.getItem('auth_token') || 
                      localStorage.getItem('token') || 
                      localStorage.getItem('careertrack_token');
        if (!token) {
            window.location.replace('/auth/login/');
        }
    } catch(e) {
        window.location.replace('/auth/login/');
    }
})();
