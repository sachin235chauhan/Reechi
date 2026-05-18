import { IsOptional, IsString, Length } from 'class-validator';

export class JoinRoomDto {
  @IsOptional()
  @IsString()
  @Length(4, 16)
  passcode?: string;
}
