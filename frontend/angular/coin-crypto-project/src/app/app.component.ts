import { Component, inject } from '@angular/core';
import { Router, RouterLink, RouterOutlet } from '@angular/router';
import { AuthService } from './auth/auth.service';
import { errorMessage } from './auth/error-message';

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [RouterLink, RouterOutlet],
  templateUrl: './app.component.html',
  styleUrl: './app.component.css'
})
export class AppComponent {
  private auth = inject(AuthService);
  private router = inject(Router);

  title = 'coin-crypto-project';
  user = this.auth.user;

  logout(): void {
    this.auth.logout().subscribe({
      next: () => this.router.navigate(['/login']),
      // Stay logged in: the cookie is still valid, so showing the login page would be misleading.
      error: error => alert(`You are still logged in. ${errorMessage(error)}`)
    });
  }
}
