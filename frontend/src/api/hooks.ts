import { useMemo } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { apiGet, apiSend } from './client';
import type { RawSkill, RawTeam, SkillStats, SkillType, TeamStats } from './types';
import { buildClubModel } from '../lib/model';

/** Teams (mit Spielern, Trainern, Stadien) und Skills, zusammengeführt zum UI-Modell. */
export function useClub() {
  const teams = useQuery({ queryKey: ['teams'], queryFn: () => apiGet<RawTeam[]>('/teams') });
  const skills = useQuery({ queryKey: ['skills'], queryFn: () => apiGet<RawSkill[]>('/skills') });
  const model = useMemo(
    () => (teams.data && skills.data ? buildClubModel(teams.data, skills.data) : undefined),
    [teams.data, skills.data]
  );
  return {
    model,
    isLoading: teams.isLoading || skills.isLoading,
    error: teams.error ?? skills.error,
    refetch: () => Promise.all([teams.refetch(), skills.refetch()])
  };
}

export function useTeamStats() {
  return useQuery({ queryKey: ['stats', 'teams'], queryFn: () => apiGet<TeamStats[]>('/stats/teams') });
}

export function useSkillStats() {
  return useQuery({ queryKey: ['stats', 'skills'], queryFn: () => apiGet<SkillStats[]>('/stats/skills') });
}

/** Nach jeder Änderung alles Fachliche neu laden (Ranglisten, Teamwerte usw. hängen zusammen). */
function useInvalidateAll() {
  const queryClient = useQueryClient();
  return () => queryClient.invalidateQueries({ predicate: q => q.queryKey[0] !== 'me' });
}

export interface PlayerInput {
  name: string;
  teamId?: number;
  imageUrl?: string;
  imageSource?: string;
  skills: Partial<Record<SkillType, number>>;
}

export function useSavePlayer() {
  const invalidate = useInvalidateAll();
  return useMutation({
    mutationFn: ({ id, input }: { id?: number; input: PlayerInput }) =>
      id == null ? apiSend('POST', '/players', input) : apiSend('PUT', `/players/${id}`, input),
    onSuccess: invalidate
  });
}

export function useDeletePlayer() {
  const invalidate = useInvalidateAll();
  return useMutation({
    mutationFn: (id: number) => apiSend('DELETE', `/players/${id}`),
    onSuccess: invalidate
  });
}

export function useTransfer() {
  const invalidate = useInvalidateAll();
  return useMutation({
    mutationFn: ({ playerId, targetTeamId, fee }: { playerId: number; targetTeamId: number; fee: number }) =>
      apiSend('POST', `/players/${playerId}/transfer`, { targetTeamId, fee }),
    onSuccess: invalidate
  });
}

// ---------- Benutzerverwaltung (nur Admin) ----------
export type Role = 'ADMIN' | 'USER';

export interface AppUser {
  id: number;
  username: string;
  role: Role;
}

export function useUsers(enabled: boolean) {
  return useQuery({ queryKey: ['users'], queryFn: () => apiGet<AppUser[]>('/users'), enabled });
}

export function useUserMutations() {
  const queryClient = useQueryClient();
  const refresh = () => queryClient.invalidateQueries({ queryKey: ['users'] });
  return {
    create: useMutation({
      mutationFn: (u: { username: string; password: string; role: Role }) => apiSend<AppUser>('POST', '/users', u),
      onSuccess: refresh
    }),
    changeRole: useMutation({
      mutationFn: ({ id, role }: { id: number; role: Role }) => apiSend<AppUser>('PUT', `/users/${id}/role`, { role }),
      onSuccess: refresh
    }),
    remove: useMutation({
      mutationFn: (id: number) => apiSend('DELETE', `/users/${id}`),
      onSuccess: refresh
    })
  };
}
