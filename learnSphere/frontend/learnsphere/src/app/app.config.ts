import { ApplicationConfig, importProvidersFrom, provideBrowserGlobalErrorListeners, provideZoneChangeDetection } from '@angular/core';
import { provideRouter, TitleStrategy, withPreloading } from '@angular/router';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { provideAnimationsAsync } from '@angular/platform-browser/animations/async';
import { provideClientHydration, withEventReplay } from '@angular/platform-browser';
import { MatSnackBarModule } from '@angular/material/snack-bar';
import { routes } from './app.routes';
import { tokenInterceptor } from '@core/auth/token.interceptor';
import { errorInterceptor } from '@core/interceptors/error.interceptor';
import { provideSessionRestore } from '@core/auth/session-restore';
import { provideSessionKeeper } from '@core/auth/session-keeper';
import { RolePreloadingStrategy } from '@core/auth/role-preloading.strategy';
import { PageTitleStrategy } from '@core/a11y/page-title.strategy';

import {
  LucideAngularModule,
  Play, Pause, Users, BookOpen, ShieldAlert, GraduationCap, Award, DollarSign, Clock, Folder, BarChart, BarChart2, Radio, Calendar, Target, Clapperboard, Megaphone, Square, Medal, Trophy, Crown, PartyPopper, Flame, MessageCircle, CornerDownLeft, Trash2, CheckCircle2, Search, Plus, Video, Star, Rocket, CheckCircle, FileText, Globe, Monitor, Ruler, User, Settings, Flag, Siren, Banknote, Zap, Hourglass, MapPin, Send, MessageSquare, X, Eye, PieChart, Percent, ExternalLink, CheckSquare, FileSpreadsheet, Activity, TrendingUp, AlertTriangle, AlertCircle, Shield, Mail, Lock, Key,
  RotateCcw, RotateCw, Volume2, VolumeX, Maximize, Minimize, PictureInPicture2, Sparkles,
  Subtitles, MoreVertical, Download, ChevronLeft, ChevronRight, ChevronDown, SlidersHorizontal, Layers, Share2, Bookmark, Code, Check,
  Sun, Moon, SunMoon, Languages, Bell, BellRing, HelpCircle, CheckCheck, Loader2, Menu,
  CreditCard, ArrowUpRight, Printer, ShoppingBag, Calculator, Pencil, Hand, PlayCircle,
  House, Compass, ClipboardList, LayoutGrid, LogOut, Upload, Building2, ArrowLeft, Info, ShieldCheck,
  AlertOctagon, ArrowRight, Ban, Bot, Copy, FileQuestion, Frown, Maximize2, MinusCircle, RefreshCw, Smile, XCircle
} from 'lucide-angular';

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    // H-03: the public entry pages are prerendered; hydration adopts their DOM instead of re-creating it.
    provideClientHydration(withEventReplay()),
    // The app's components update state inside subscriptions, timers and websocket callbacks
    // without notifying Angular; they were written for zone-based change detection (post-W6 audit).
    provideZoneChangeDetection({ eventCoalescing: true }),
    // W7-02: role areas are lazy; after sign-in only the user's own area is preloaded.
    provideRouter(routes, withPreloading(RolePreloadingStrategy)),
    // H-04 (WCAG 2.4.2): each screen sets its own document title.
    { provide: TitleStrategy, useClass: PageTitleStrategy },
    provideHttpClient(withInterceptors([tokenInterceptor, errorInterceptor])),
    provideSessionRestore(),
    provideSessionKeeper(),
    provideAnimationsAsync(),
    importProvidersFrom(
      MatSnackBarModule,
      LucideAngularModule.pick({
        Play, Pause, Users, BookOpen, ShieldAlert, GraduationCap, Award, DollarSign, Clock, Folder, BarChart, BarChart2, Radio, Calendar, Target, Clapperboard, Megaphone, Square, Medal, Trophy, Crown, PartyPopper, Flame, MessageCircle, CornerDownLeft, Trash2, CheckCircle2, Search, Plus, Video, Star, Rocket, CheckCircle, FileText, Globe, Monitor, Ruler, User, Settings, Flag, Siren, Banknote, Zap, Hourglass, MapPin, Send, MessageSquare, X, Eye, PieChart, Percent, ExternalLink, CheckSquare, FileSpreadsheet, Activity, TrendingUp, AlertTriangle, AlertCircle, Shield, Mail, Lock, Key,
        RotateCcw, RotateCw, Volume2, VolumeX, Maximize, Minimize, PictureInPicture2, Sparkles,
        Subtitles, MoreVertical, Download, ChevronLeft, ChevronRight, ChevronDown, SlidersHorizontal, Layers, Share2, Bookmark, Code, Check,
        Sun, Moon, SunMoon, Languages, Bell, BellRing, HelpCircle, CheckCheck, Loader2, Menu,
        CreditCard, ArrowUpRight, Printer, ShoppingBag, Calculator, Pencil, Hand, PlayCircle,
  House, Compass, ClipboardList, LayoutGrid, LogOut, Upload, Building2, ArrowLeft, Info, ShieldCheck,
  AlertOctagon, ArrowRight, Ban, Bot, Copy, FileQuestion, Frown, Maximize2, MinusCircle, RefreshCw, Smile, XCircle
      })
    ),
  ]
};