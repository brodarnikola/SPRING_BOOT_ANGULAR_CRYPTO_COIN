import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../enviroments';
import { WalletDetailsResponse } from '../model/walletDetailsResponse';

@Injectable({
  providedIn: 'root'
})
export class WalletService {
  private apiUrl = `${environment.apiUrl}/api/coin`;

  constructor(private http: HttpClient) { }

  getCurrentUserWalletDetails(): Observable<WalletDetailsResponse> {
    return this.http.get<WalletDetailsResponse>(`${this.apiUrl}/wallets/me/details`);
  }

  /** Only for admins. */
  getWalletDetails(userId: number): Observable<WalletDetailsResponse> {
    return this.http.get<WalletDetailsResponse>(`${this.apiUrl}/wallets/details?idUser=${userId}`);
  }
}