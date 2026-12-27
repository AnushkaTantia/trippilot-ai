import { useCallback } from 'react'

import { useAuth } from '../context/AuthContext'
import { getSightPhotos } from '../services/destinationService'
import type { Sight, SightPhoto } from '../types/destination'
import { useLoad } from './useLoad'

const NONE: Record<string, SightPhoto> = {}

/** Photos for the sights of a trip. Without them the trip is still complete. Wrap `sights` in useMemo. */
export function useSightPhotos(town: string, sights: Sight[]) {
  const token = useAuth().token ?? ''
  const load = useCallback(() => getSightPhotos(town, sights, token), [town, sights, token])
  const { data, error } = useLoad(load)
  return { photos: data ?? NONE, isLoading: !data && !error }
}
