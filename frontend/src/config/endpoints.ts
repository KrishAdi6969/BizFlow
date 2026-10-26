export const ENDPOINTS = {
    auth: {
        signUp: {
            url: 'auth/signup',
            method: 'POST',
        },
        loginWithEmailAndPassword: {
            url: 'auth/login',
            method: 'POST',
        },
        loginWithGoogle: {
            url: 'auth/google/login',
            method: 'POST',
        },
        forgotPassword: {
            url: 'auth/password/forgot',
            method: 'POST',
        },
        resetPassword: {
            url: 'auth/password/reset',
            method: 'POST',
        }
    }
}