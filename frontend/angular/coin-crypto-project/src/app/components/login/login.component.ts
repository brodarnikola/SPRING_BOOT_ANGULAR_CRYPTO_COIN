import { Component, inject } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { AuthService } from '../../auth/auth.service';
import { errorMessage } from '../../auth/error-message';

@Component({
  selector: 'app-login',
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink],
  templateUrl: './login.component.html',
  styleUrl: '../../auth/auth-form.css'
})
export class LoginComponent {
  private auth = inject(AuthService);
  private router = inject(Router);
  private route = inject(ActivatedRoute);

  form = inject(NonNullableFormBuilder).group({
    email: ['', Validators.required],
    password: ['', Validators.required]
  });
  submitting = false;
  error = '';

  submit(): void {
    if (this.submitting) {
      return;
    }
    if (this.form.invalid) {
      this.error = 'Enter your email and password.';
      return;
    }
    this.submitting = true;
    this.error = '';
    const { email, password } = this.form.getRawValue();
    this.auth.login(email.trim(), password).subscribe({
      next: () => this.router.navigateByUrl(this.route.snapshot.queryParamMap.get('returnUrl') ?? '/'),
      error: error => {
        this.error = errorMessage(error);
        this.submitting = false;
      }
    });
  }
}
