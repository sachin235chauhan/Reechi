import { IsEnum, IsInt, IsOptional, IsString, Length, Max, Min } from 'class-validator';
import { RoomType } from '@prisma/client';

export class CreateRoomDto {
  @IsString()
  @Length(1, 80)
  title!: string;

  @IsOptional()
  @IsString()
  @Length(0, 300)
  description?: string;

  @IsString()
  @Length(1, 30)
  category!: string;

  @IsString()
  @Length(2, 10)
  language!: string;

  @IsOptional()
  @IsEnum(RoomType)
  type?: RoomType;

  @IsInt()
  @Min(2)
  @Max(12)
  maxSeats: number = 8;

  @IsOptional()
  @IsString()
  @Length(4, 16)
  passcode?: string;
}
