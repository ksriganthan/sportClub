// Formen der JSON-Antworten des Spring-Backends.
// Jackson schreibt wiederholte Objekte mit @JsonIdentityInfo (Team, Coach) nur als ID: daher Ref<T>.
export type Ref<T> = T | number;

export type SkillType = 'Attack' | 'Defence' | 'Keeper' | 'Mental' | 'Technic' | 'Physic';

export interface RawPlayerSkill {
  key: { skillID: number; playerID: number };
  skillLevel: number | null;
}

export interface RawPlayer {
  playerID: number;
  name: string;
  imageUrl?: string | null;
  imageSource?: string | null;
  skills: RawPlayerSkill[];
}

export interface RawStadium {
  stadiumID: number;
  name: string;
  ort: string;
}

export interface RawCoach {
  coachID: number;
  name: string;
  players?: RawPlayer[];
}

export interface RawTeam {
  teamID: number;
  name: string;
  netWorth: number;
  players: RawPlayer[];
  coaches: Ref<RawCoach>[];
  stadium: Ref<RawStadium> | null;
}

export interface RawSkill {
  skillID: number;
  skill: SkillType;
}

export interface TeamStats {
  teamID: number;
  name: string;
  playerCount: number;
  averageSkill: number;
  netWorth: number;
  bestPlayer: string | null;
}

export interface SkillStats {
  skillID: number;
  skill: SkillType;
  playerCount: number;
  averageLevel: number;
  bestLevel: number | null;
  bestPlayer: string | null;
}

export interface CsrfInfo {
  headerName: string;
  parameterName: string;
  token: string;
}

export interface Me {
  username: string;
  roles: string[];
  csrf: CsrfInfo;
}

// ---------- Agent ----------
export interface AgentToolCall {
  tool: string;
  input: Record<string, unknown>;
  result: string;
  error: boolean;
}

export interface AgentAnswer {
  answer: string;
  toolCalls: AgentToolCall[];
  inputTokens: number;
  outputTokens: number;
}

export interface AgentExchange {
  question: string;
  answer: string;
}
