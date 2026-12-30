import { Routes } from '@angular/router';
import { adminGuard, loggedInGuard, ownWalletGuard } from './auth/auth.guards';
import { ExchangeRateAnalyticsComponent } from './components/exchange-rate-analytics/exchange-rate-analytics.component';
import { LoginComponent } from './components/login/login.component';
import { RegisterComponent } from './components/register/register.component';
import { UserInfoComponent } from './components/user-info/user-info.component';
import { UserListComponent } from './components/user-list/user-list.component';

export const routes: Routes = [
    {path: 'login', component: LoginComponent},
    {path: 'register', component: RegisterComponent},
    {path: '', component: UserListComponent, pathMatch: 'full', canActivate: [adminGuard]},
    {path: 'user-info/:id', component: UserInfoComponent, canActivate: [ownWalletGuard]},
    {path: 'exchange-rates', component: ExchangeRateAnalyticsComponent, canActivate: [loggedInGuard]}
];
