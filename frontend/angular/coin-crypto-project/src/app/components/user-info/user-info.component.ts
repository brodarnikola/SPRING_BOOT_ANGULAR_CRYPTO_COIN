import { Component, OnInit } from '@angular/core';
import { ActivatedRoute } from '@angular/router';  
import { UserService } from '../../services/user.service';
import { WalletService } from '../../services/wallet.service';
import { User } from '../../model/user';
import { Wallet } from '../../model/wallet'; // Assuming you have a Wallet model
import { CommonModule } from '@angular/common';
import { EMPTY, catchError, forkJoin, switchMap } from 'rxjs';
import { errorMessage } from '../../auth/error-message';

@Component({
  selector: 'app-user-info', 
  standalone: true,
  imports: [CommonModule],
  templateUrl: './user-info.component.html',
  styleUrls: ['./user-info.component.css']
})
export class UserInfoComponent implements OnInit {
  user: User | undefined;  // user: User | null = null; // Initialize as null or a default user object
  wallets: Wallet[] = [];
  totalWorth: number = 0;
  lastPurchase: Wallet | undefined;

  error = '';

  constructor(private route: ActivatedRoute, private walletService: WalletService, private userService: UserService) { }

  /** Shows the user from the route, or the logged-in user when the route has no ID. */
  ngOnInit(): void {
    this.route.paramMap.pipe(
      switchMap(params => {
        this.user = undefined;
        this.error = '';
        const id = params.get('id');
        return forkJoin(id === null
          ? { user: this.userService.getCurrentUser(), details: this.walletService.getCurrentUserWalletDetails() }
          : { user: this.userService.getUser(+id), details: this.walletService.getWalletDetails(+id) }
        ).pipe(catchError(error => {
          this.error = errorMessage(error);
          return EMPTY;
        }));
      })
    ).subscribe(({ user, details }) => {
      this.user = user;
      this.wallets = details.wallets.sort((a, b) => new Date(b.countTimeStamp).getTime() - new Date(a.countTimeStamp).getTime());
      this.totalWorth = details.totalWorth;
      this.lastPurchase = details.lastPurchase ?? undefined;
    });
  }

}
