import React from "react";
import Svg, {
  Circle,
  Defs,
  Ellipse,
  LinearGradient,
  Path,
  Stop,
} from "react-native-svg";
import type { ReactionEmoji } from "../lib/types";

export interface UnisexReactionSpec {
  key: ReactionEmoji;
  tint: string;
}

/**
 * 6 reações básicas e unissex (somente desenho vetorial expressivo, sem texto e sem emoji do sistema).
 */
export const UNISEX_REACTIONS: UnisexReactionSpec[] = [
  { key: "FIRE", tint: "#F97316" },
  { key: "HEART", tint: "#F43F5E" },
  { key: "CLAP", tint: "#F59E0B" },
  { key: "MUSCLE", tint: "#EAB308" },
  { key: "SHOCK", tint: "#A855F7" },
  { key: "TROPHY", tint: "#FBBF24" },
];

interface ReactionIconProps {
  type: ReactionEmoji;
  size?: number;
}

/**
 * Ilustrações vetoriais autorais no estilo emoji minimalista e unissex (sem texto).
 */
export const ReactionIcon = React.memo(function ReactionIcon({
  type,
  size = 24,
}: ReactionIconProps) {
  switch (type) {
    case "FIRE":
      return (
        <Svg width={size} height={size} viewBox="0 0 32 32">
          <Defs>
            <LinearGradient id="fireOuter" x1="0" y1="0" x2="0" y2="1">
              <Stop offset="0%" stopColor="#FF9A2E" />
              <Stop offset="55%" stopColor="#FF4D2D" />
              <Stop offset="100%" stopColor="#DC2626" />
            </LinearGradient>
            <LinearGradient id="fireInner" x1="0" y1="0" x2="0" y2="1">
              <Stop offset="0%" stopColor="#FEF08A" />
              <Stop offset="100%" stopColor="#F97316" />
            </LinearGradient>
          </Defs>
          <Path
            d="M16.8 3.2C17.4 7.4 14.3 9.7 13.8 12.6C13.3 15.1 15.1 16.5 16.2 16.5C18.5 16.5 19.6 13.8 19.2 11.2C22.9 13.3 25.4 16.9 25.4 20.6C25.4 25.6 21.3 29 16 29C10.7 29 6.6 25.5 6.6 20.5C6.6 15.5 10.2 11.4 12.5 8.1C14.1 5.8 15.1 4.2 16.8 3.2Z"
            fill="url(#fireOuter)"
          />
          <Path
            d="M16.2 14.2C18.8 16.4 20.5 18.8 20.5 21.5C20.5 24.4 18.5 26.4 16 26.4C13.5 26.4 11.5 24.4 11.5 21.6C11.5 19.2 13.1 17.4 14.6 16C15.2 15.4 15.8 14.8 16.2 14.2Z"
            fill="url(#fireInner)"
          />
        </Svg>
      );

    case "HEART":
      return (
        <Svg width={size} height={size} viewBox="0 0 32 32">
          <Defs>
            <LinearGradient id="heartGrad" x1="0" y1="0" x2="1" y2="1">
              <Stop offset="0%" stopColor="#FB7185" />
              <Stop offset="55%" stopColor="#F43F5E" />
              <Stop offset="100%" stopColor="#BE123C" />
            </LinearGradient>
          </Defs>
          <Path
            d="M16 27.6C15.5 27.6 15 27.4 14.6 27.1C9.5 23.1 4.2 18.6 4.2 12.4C4.2 8.2 7.4 5.2 11.2 5.2C13.4 5.2 15.1 6.3 16 7.8C16.9 6.3 18.6 5.2 20.8 5.2C24.6 5.2 27.8 8.2 27.8 12.4C27.8 18.6 22.5 23.1 17.4 27.1C17 27.4 16.5 27.6 16 27.6Z"
            fill="url(#heartGrad)"
          />
          <Ellipse
            cx="10.8"
            cy="10.5"
            rx="2.3"
            ry="1.3"
            transform="rotate(-30 10.8 10.5)"
            fill="#FFFFFF"
            fillOpacity={0.36}
          />
        </Svg>
      );

    case "CLAP":
      return (
        <Svg width={size} height={size} viewBox="0 0 32 32">
          <Defs>
            <LinearGradient id="clapBack" x1="0" y1="0" x2="1" y2="1">
              <Stop offset="0%" stopColor="#FDE047" />
              <Stop offset="100%" stopColor="#D97706" />
            </LinearGradient>
            <LinearGradient id="clapFront" x1="0" y1="0" x2="1" y2="1">
              <Stop offset="0%" stopColor="#FEF08A" />
              <Stop offset="100%" stopColor="#F59E0B" />
            </LinearGradient>
          </Defs>
          {/* Raios sutis de aplauso */}
          <Path
            d="M12.5 5.2L11.2 2.8M17.2 4.4L17.9 2M8.8 8.4L6.3 7.2"
            stroke="#FBBF24"
            strokeWidth="2"
            strokeLinecap="round"
          />
          {/* Mão de trás */}
          <Path
            d="M15.2 8.8L22.3 15.9C24.7 18.3 24.7 22.2 22.3 24.6C19.9 27 16 27 13.6 24.6L8.2 19.2C7.4 18.4 7.4 17.1 8.2 16.3C9 15.5 10.3 15.5 11.1 16.3L13.1 18.3L10.4 13.6C9.8 12.6 10.2 11.3 11.2 10.7C12.2 10.1 13.5 10.5 14.1 11.5L15.6 13.8L13.5 10.3C12.9 9.3 13.9 7.8 15.2 8.8Z"
            fill="url(#clapBack)"
          />
          {/* Mão da frente */}
          <Path
            d="M18.6 9.8L25 16.2C27.2 18.4 27.2 22 25 24.2C22.8 26.4 19.2 26.4 17 24.2L12.1 19.3C11.4 18.6 11.4 17.5 12.1 16.8C12.8 16.1 13.9 16.1 14.6 16.8L16.4 18.6L14 14.3C13.5 13.4 13.8 12.3 14.7 11.8C15.6 11.3 16.7 11.6 17.2 12.5L18.4 14.4L16.9 11.4C16.4 10.4 17.6 8.9 18.6 9.8Z"
            fill="url(#clapFront)"
            stroke="#B45309"
            strokeOpacity={0.35}
            strokeWidth="0.9"
          />
        </Svg>
      );

    case "MUSCLE":
      return (
        <Svg width={size} height={size} viewBox="0 0 32 32">
          <Defs>
            <LinearGradient id="armGrad" x1="0" y1="0" x2="1" y2="1">
              <Stop offset="0%" stopColor="#FDE047" />
              <Stop offset="60%" stopColor="#F59E0B" />
              <Stop offset="100%" stopColor="#D97706" />
            </LinearGradient>
          </Defs>
          {/* Braço flexionado estilizado unissex */}
          <Path
            d="M10.4 7.4C12.1 6.7 14 7.4 14.7 9.1L15.1 10.2C15.4 11 14.9 11.9 14.1 12.2L12.5 12.8L13.3 17.1C14.7 15.7 16.7 14.9 19 14.9C23.4 14.9 26.8 18.1 26.8 22.1C26.8 25.9 23.6 28.4 18.7 28.4H11.6C8.1 28.4 5.8 26.1 5.6 22.5L5.2 13.3C5.1 10.7 6.8 8.7 9.3 7.8L10.4 7.4Z"
            fill="url(#armGrad)"
          />
          {/* Contorno do bíceps + brilho */}
          <Path
            d="M13.6 19.6C15.2 17.6 17.8 16.8 20.6 17.6"
            stroke="#92400E"
            strokeOpacity={0.45}
            strokeWidth="1.7"
            strokeLinecap="round"
            fill="none"
          />
          <Path
            d="M23.6 9.2L25.4 7.4M26.5 12.5L28.7 12"
            stroke="#FDE047"
            strokeWidth="1.8"
            strokeLinecap="round"
          />
        </Svg>
      );

    case "SHOCK":
      return (
        <Svg width={size} height={size} viewBox="0 0 32 32">
          <Defs>
            <LinearGradient id="faceGrad" x1="0" y1="0" x2="0" y2="1">
              <Stop offset="0%" stopColor="#FDE047" />
              <Stop offset="70%" stopColor="#FACC15" />
              <Stop offset="100%" stopColor="#EA580C" />
            </LinearGradient>
          </Defs>
          {/* Rosto desenhado impressionado / "uau" (unissex) */}
          <Circle cx="16" cy="16.5" r="12.2" fill="url(#faceGrad)" />
          {/* Olhos brilhantes */}
          <Circle cx="11.6" cy="14.2" r="2.1" fill="#1F2937" />
          <Circle cx="20.4" cy="14.2" r="2.1" fill="#1F2937" />
          <Circle cx="11" cy="13.5" r="0.7" fill="#FFFFFF" />
          <Circle cx="19.8" cy="13.5" r="0.7" fill="#FFFFFF" />
          {/* Sobrancelhas arqueadas */}
          <Path
            d="M9.4 10.6C10.4 9.7 12.1 9.6 13.1 10.3M18.9 10.3C19.9 9.6 21.6 9.7 22.6 10.6"
            stroke="#78350F"
            strokeWidth="1.6"
            strokeLinecap="round"
            fill="none"
          />
          {/* Boca "O" impressionada */}
          <Ellipse cx="16" cy="21.5" rx="2.7" ry="3.3" fill="#7C2D12" />
          <Ellipse cx="16" cy="22.8" rx="1.6" ry="1.2" fill="#FB7185" />
          {/* Estrelinha de destaque */}
          <Path
            d="M26.8 5.2L27.5 7.1L29.4 7.8L27.5 8.5L26.8 10.4L26.1 8.5L24.2 7.8L26.1 7.1Z"
            fill="#C084FC"
          />
        </Svg>
      );

    case "TROPHY":
    default:
      return (
        <Svg width={size} height={size} viewBox="0 0 32 32">
          <Defs>
            <LinearGradient id="trophyGrad" x1="0" y1="0" x2="1" y2="1">
              <Stop offset="0%" stopColor="#FEF08A" />
              <Stop offset="55%" stopColor="#F59E0B" />
              <Stop offset="100%" stopColor="#B45309" />
            </LinearGradient>
          </Defs>
          {/* Alças laterais */}
          <Path
            d="M9.4 8.2H6.4C5.4 8.2 4.8 9 5 10C5.5 13.1 7.2 15.2 10 15.6M22.6 8.2H25.6C26.6 8.2 27.2 9 27 10C26.5 13.1 24.8 15.2 22 15.6"
            stroke="#F59E0B"
            strokeWidth="2.2"
            strokeLinecap="round"
            fill="none"
          />
          {/* Taça */}
          <Path
            d="M9.2 6.2H22.8V12.8C22.8 16.9 19.8 20.1 16 20.1C12.2 20.1 9.2 16.9 9.2 12.8V6.2Z"
            fill="url(#trophyGrad)"
          />
          {/* Estrela central */}
          <Path
            d="M16 9.5L17.1 11.7L19.5 12L17.7 13.7L18.2 16.1L16 14.9L13.8 16.1L14.3 13.7L12.5 12L14.9 11.7Z"
            fill="#FFFBEB"
          />
          {/* Pedestal */}
          <Path
            d="M14.2 19.8H17.8V23.4H14.2Z"
            fill="#D97706"
          />
          <Path
            d="M10.4 23.2H21.6C22.2 23.2 22.6 23.7 22.6 24.3V26.4H9.4V24.3C9.4 23.7 9.8 23.2 10.4 23.2Z"
            fill="#92400E"
          />
        </Svg>
      );
  }
});
