import { Component, inject, signal } from '@angular/core';
import { bootstrapApplication } from '@angular/platform-browser';
import { HttpClient, HttpErrorResponse, HttpInterceptorFn, provideHttpClient, withInterceptors } from '@angular/common/http';
import { from, switchMap } from 'rxjs';
import Keycloak from 'keycloak-js';

const keycloak = new Keycloak({ url: 'http://localhost:8080', realm: 'bdcc', clientId: 'angular-app' });
const bearer: HttpInterceptorFn = (req, next) => {
  if (!req.url.startsWith('/api/')) return next(req);
  return from(keycloak.updateToken(30)).pipe(switchMap(() => {
    if (!keycloak.token) throw new Error('Session expirée : reconnectez-vous.');
    return next(req.clone({ setHeaders: { Authorization: `Bearer ${keycloak.token}` } }));
  }));
};
interface Product { id: number; name: string; price: number; }
interface Customer { id: number; name: string; email: string; }
@Component({
  selector: 'app-root', standalone: true,
  template: `
    <header><div><span>ACTIVITÉ PRATIQUE 05</span><h1>Sécurité des systèmes distribués</h1>
      <p>OAuth 2.0 · OpenID Connect · Keycloak 19</p></div>
      <button (click)="logout()">Se déconnecter</button></header>
    <main>
      <section class="identity"><h2>Session authentifiée</h2>
        <p>Bonjour <strong>{{ username }}</strong> · Rôles : {{ roles.join(', ') }}</p>
        <p>Connexion par code d’autorisation avec PKCE. Le jeton est conservé en mémoire.</p></section>
      <nav aria-label="Services"><button (click)="load()" [disabled]="loading()">{{ loading() ? 'Chargement…' : 'Charger les données' }}</button>
        <button (click)="admin()" [disabled]="loading()">Tester l’accès ADMIN</button></nav>
      <p role="status" aria-live="polite">{{ status() }}</p>
      <div class="grid"><section><h2>Produits <small>product-service</small></h2>
        <table><caption>Catalogue de démonstration</caption><thead><tr><th scope="col">Nom</th><th scope="col">Prix (MAD)</th></tr></thead><tbody>
          @for (p of products(); track p.id) { <tr><td>{{ p.name }}</td><td>{{ p.price }}</td></tr> }
        </tbody></table></section>
        <section><h2>Clients <small>customer-service</small></h2>
        <table><caption>Clients fictifs</caption><thead><tr><th scope="col">Nom</th><th scope="col">Email</th></tr></thead><tbody>
          @for (c of customers(); track c.id) { <tr><td>{{ c.name }}</td><td>{{ c.email }}</td></tr> }
        </tbody></table></section></div>
      <footer>Les deux API valident la signature, l’émetteur, l’audience et la validité du JWT.</footer>
    </main>`
})
class App {
  private http = inject(HttpClient);
  username = keycloak.tokenParsed?.['preferred_username'] ?? '';
  roles = keycloak.realmAccess?.roles.filter(r => r === 'USER' || r === 'ADMIN') ?? [];
  products = signal<Product[]>([]);
  customers = signal<Customer[]>([]);
  status = signal('Choisissez une action. user1 : USER. user2 : USER + ADMIN.');
  loading = signal(false);
  async load() {
    this.loading.set(true);
    try {
      const { firstValueFrom } = await import('rxjs');
      // Renouveler une seule fois avant les deux requêtes pour éviter une rotation concurrente.
      await keycloak.updateToken(30);
      const products = await firstValueFrom(this.http.get<Product[]>('/api/products'));
      const customers = await firstValueFrom(this.http.get<Customer[]>('/api/customers'));
      this.products.set(products); this.customers.set(customers);
      this.status.set('Les deux services ont répondu : HTTP 200.');
    } catch (error) { this.failed(error); }
    finally { this.loading.set(false); }
  }
  async admin() {
    this.loading.set(true);
    try {
      const { firstValueFrom } = await import('rxjs');
      const result = await firstValueFrom(this.http.get<{message: string}>('/api/products/admin'));
      this.status.set('HTTP 200 — ' + result.message);
    } catch (error) { this.failed(error); }
    finally { this.loading.set(false); }
  }
  private failed(error: unknown) {
    this.status.set(error instanceof HttpErrorResponse
      ? error.status === 403 ? 'HTTP 403 — rôle ADMIN requis.' : `Erreur HTTP ${error.status}. Vérifiez les services et la session.`
      : 'Session indisponible : reconnectez-vous.');
  }
  logout() { void keycloak.logout({ redirectUri: location.origin + '/' }); }
}
keycloak.init({ onLoad: 'login-required', pkceMethod: 'S256', checkLoginIframe: false })
  .then(authenticated => {
    if (authenticated) return bootstrapApplication(App, { providers: [provideHttpClient(withInterceptors([bearer]))] });
    return undefined;
  })
  .catch(() => { document.body.textContent = 'Connexion impossible. Vérifiez Keycloak sur http://localhost:8080 puis rechargez la page.'; });
