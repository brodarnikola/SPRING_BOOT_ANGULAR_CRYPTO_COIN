import { Component, OnInit } from '@angular/core';
import { UserService } from '../../services/user.service';
import { Router } from '@angular/router';
import { User } from '../../model/user';
import { CommonModule } from '@angular/common';
import { errorMessage } from '../../auth/error-message';
import { ExchangeRateAnalyticsComponent } from '../exchange-rate-analytics/exchange-rate-analytics.component';


@Component({
  selector: 'app-user-list', 
  templateUrl: './user-list.component.html',
  styleUrls: ['./user-list.component.css'],
  standalone: true,
  imports: [CommonModule, ExchangeRateAnalyticsComponent]
})
export class UserListComponent implements OnInit {
  users: User[] = []; // Adjust the type based on your User model

  error = '';

  constructor(private userService: UserService, private router: Router) {}

  ngOnInit(): void {
    this.userService.getAllUsers().subscribe({
      next: (data: User[]) => this.users = data,
      error: error => this.error = errorMessage(error)
    });
  }

  goToUserDetail(userId: number): void {
    this.router.navigate(['/user-info', userId]);
  }
}
