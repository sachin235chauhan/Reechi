import { Body, Controller, Post } from '@nestjs/common';
import { ApiTags } from '@nestjs/swagger';
import { IsString, MinLength } from 'class-validator';

import { AuthService, AuthSession } from './auth.service';

class FirebaseExchangeDto {
  @IsString()
  @MinLength(20)
  firebaseIdToken!: string;
}

@ApiTags('auth')
@Controller('auth')
export class AuthController {
  constructor(private readonly auth: AuthService) {}

  /** POST /auth/firebase-exchange — Firebase ID token → Reechi JWT. */
  @Post('firebase-exchange')
  exchange(@Body() dto: FirebaseExchangeDto): Promise<AuthSession> {
    return this.auth.exchangeFirebaseToken(dto.firebaseIdToken);
  }
}
