export const environment = {
    production: true,
    // Appel direct à l'API Render (CORS autorisé pour https://bibesta.netlify.app).
    // Évite le timeout 504 du proxy Netlify quand Render sort du cold start.
    apiUrl: 'https://bibesta-api.onrender.com/api'
};