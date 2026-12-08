// Agrega el token CSRF a toda petición que haga HTMX (incluye POST, DELETE y subidas de archivos)
document.addEventListener('htmx:configRequest', (e) => {
    const token = document.querySelector('meta[name=_csrf]').content;
    const header = document.querySelector('meta[name=_csrf_header]').content;
    e.detail.headers[header] = token;
});
