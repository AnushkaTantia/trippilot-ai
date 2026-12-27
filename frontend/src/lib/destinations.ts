export type DestinationKind = 'beach' | 'mountain' | 'history' | 'temple'

interface PhotoCredit {
  author: string
  license: string
  licenseUrl: string
  /** The page of the photo on Wikimedia Commons */
  page: string
}

export interface Destination {
  id: string
  name: string
  state: string
  line: string
  /** Months with good weather, from 1 to 12, in the order of the season */
  months: number[]
  kinds: DestinationKind[]
  /** Rooms and food cost less here than in most places people travel to. */
  isLowCost: boolean
  photo: PhotoCredit & { small: string; large: string; alt: string }
}

const files = import.meta.glob<string>('../assets/photos/*.webp', {
  eager: true,
  query: '?url',
  import: 'default',
})

export const photoFile = (id: string, width: number) => files[`../assets/photos/${id}-${width}.webp`]

function photo(id: string, alt: string, credit: PhotoCredit) {
  return { ...credit, alt, small: photoFile(id, 640), large: photoFile(id, 1280) }
}

/** Places that people love, the best known first. */
export const DESTINATIONS: Destination[] = [
  {
    id: 'goa',
    name: 'Goa',
    state: 'Goa',
    line: 'Beaches, forts and old churches',
    months: [11, 12, 1, 2],
    kinds: ['beach', 'history'],
    isLowCost: false,
    photo: photo('goa', 'Palm trees on Palolem beach in Goa', {
      author: 'iMahesh',
      license: 'CC BY-SA 4.0',
      licenseUrl: 'https://creativecommons.org/licenses/by-sa/4.0',
      page: 'https://commons.wikimedia.org/wiki/File:Palolem_Beach,_South_Goa.jpg',
    }),
  },
  {
    id: 'jaipur',
    name: 'Jaipur',
    state: 'Rajasthan',
    line: 'The pink city, with hill forts and bazaars',
    months: [10, 11, 12, 1, 2, 3],
    kinds: ['history'],
    isLowCost: false,
    photo: photo('jaipur', 'The pink front of Hawa Mahal in Jaipur', {
      author: 'Chainwit.',
      license: 'CC BY-SA 4.0',
      licenseUrl: 'https://creativecommons.org/licenses/by-sa/4.0',
      page: 'https://commons.wikimedia.org/wiki/File:East_facade_Hawa_Mahal_Jaipur_from_ground_level_(July_2022)_-_img_01.jpg',
    }),
  },
  {
    id: 'munnar',
    name: 'Munnar',
    state: 'Kerala',
    line: 'Tea gardens and cool hills',
    months: [9, 10, 11, 12, 1, 2, 3, 4, 5],
    kinds: ['mountain'],
    isLowCost: false,
    photo: photo('munnar', 'Green tea gardens in the hills of Munnar', {
      author: 'Joydeep Chakraborty',
      license: 'CC BY-SA 4.0',
      licenseUrl: 'https://creativecommons.org/licenses/by-sa/4.0',
      page: 'https://commons.wikimedia.org/wiki/File:Munnar_tea_garden_Nov-2026_2.jpg',
    }),
  },
  {
    id: 'varanasi',
    name: 'Varanasi',
    state: 'Uttar Pradesh',
    line: 'Morning boats and evening prayers on the Ganga',
    months: [10, 11, 12, 1, 2, 3],
    kinds: ['temple'],
    isLowCost: true,
    photo: photo('varanasi', 'Steps and old houses on the Ganga in Varanasi', {
      author: 'Ninara',
      license: 'CC BY 2.0',
      licenseUrl: 'https://creativecommons.org/licenses/by/2.0',
      page: 'https://commons.wikimedia.org/wiki/File:Varanasi,_India_(33483934528).jpg',
    }),
  },
  {
    id: 'puri',
    name: 'Puri',
    state: 'Odisha',
    line: 'Jagannath Temple, the sea and the Konark Sun Temple',
    months: [10, 11, 12, 1, 2],
    kinds: ['beach', 'temple'],
    isLowCost: true,
    photo: photo('puri', 'The Konark Sun Temple near Puri', {
      author: 'Joydeep Chakraborty',
      license: 'CC BY-SA 4.0',
      licenseUrl: 'https://creativecommons.org/licenses/by-sa/4.0',
      page: 'https://commons.wikimedia.org/wiki/File:Konark_Sun_Temple_Puri_district,_Odisha,_India_3.jpg',
    }),
  },
  {
    id: 'udaipur',
    name: 'Udaipur',
    state: 'Rajasthan',
    line: 'Palaces around a lake',
    months: [7, 8, 9, 10, 11, 12, 1, 2, 3],
    kinds: ['history'],
    isLowCost: false,
    photo: photo('udaipur', 'A palace above the lake in Udaipur', {
      author: 'Jakub Hałun',
      license: 'CC BY-SA 4.0',
      licenseUrl: 'https://creativecommons.org/licenses/by-sa/4.0',
      page: 'https://commons.wikimedia.org/wiki/File:Shiv_Niwas_Palace,_Udaipur,_20191207_1409_7147.jpg',
    }),
  },
  {
    id: 'manali',
    name: 'Manali',
    state: 'Himachal Pradesh',
    line: 'Green valleys, and snow in winter',
    months: [12, 1, 2, 3, 4, 5, 6, 10],
    kinds: ['mountain'],
    isLowCost: false,
    photo: photo('manali', 'Snowy mountains above Solang Valley near Manali', {
      author: 'Harvinder Chandigarh',
      license: 'CC BY-SA 4.0',
      licenseUrl: 'https://creativecommons.org/licenses/by-sa/4.0',
      page: 'https://commons.wikimedia.org/wiki/File:Solang_Valley_,Manali,_Himachal_Pardes,_India.JPG',
    }),
  },
  {
    id: 'agra',
    name: 'Agra',
    state: 'Uttar Pradesh',
    line: 'The Taj Mahal and Agra Fort',
    months: [10, 11, 12, 1, 2, 3],
    kinds: ['history'],
    isLowCost: false,
    photo: photo('agra', 'The Taj Mahal and its reflection in the river', {
      author: 'Antrix3',
      license: 'CC BY-SA 4.0',
      licenseUrl: 'https://creativecommons.org/licenses/by-sa/4.0',
      page: 'https://commons.wikimedia.org/wiki/File:Aks_The_Reflection_Taj_Mahal.jpg',
    }),
  },
  {
    id: 'kochi',
    name: 'Kochi',
    state: 'Kerala',
    line: 'Fishing nets, old streets and backwaters',
    months: [10, 11, 12, 1, 2, 3],
    kinds: ['beach', 'history'],
    isLowCost: false,
    photo: photo('kochi', 'Chinese fishing nets at sunset in Kochi', {
      author: 'Vyacheslav Argenberg',
      license: 'CC BY 4.0',
      licenseUrl: 'https://creativecommons.org/licenses/by/4.0',
      page: 'https://commons.wikimedia.org/wiki/File:Kochi,_Chinese_fishing_nets,_Kerala,_India.jpg',
    }),
  },
  {
    id: 'srinagar',
    name: 'Srinagar',
    state: 'Jammu and Kashmir',
    line: 'Boats on Dal Lake and gardens in bloom',
    months: [4, 5, 6, 7, 8, 9, 10],
    kinds: ['mountain'],
    isLowCost: false,
    photo: photo('srinagar', 'Boats on Dal Lake below snowy mountains', {
      author: 'Suhail Skindar Sofi',
      license: 'CC BY-SA 4.0',
      licenseUrl: 'https://creativecommons.org/licenses/by-sa/4.0',
      page: 'https://commons.wikimedia.org/wiki/File:Dal_Lake_Hazratbal_Srinagar.jpg',
    }),
  },
  {
    id: 'rishikesh',
    name: 'Rishikesh',
    state: 'Uttarakhand',
    line: 'Yoga, rafting and the evening aarti',
    months: [9, 10, 11, 2, 3, 4, 5],
    kinds: ['mountain', 'temple'],
    isLowCost: true,
    photo: photo('rishikesh', 'A footbridge over the Ganga in Rishikesh', {
      author: 'Kaustubh Nayyar',
      license: 'CC BY-SA 4.0',
      licenseUrl: 'https://creativecommons.org/licenses/by-sa/4.0',
      page: 'https://commons.wikimedia.org/wiki/File:Rishikesh-Lakshman_Jhula_by_Kaustubh_Nayyar.jpg',
    }),
  },
  {
    id: 'darjeeling',
    name: 'Darjeeling',
    state: 'West Bengal',
    line: 'The toy train, tea and Kangchenjunga',
    months: [3, 4, 5, 10, 11],
    kinds: ['mountain'],
    isLowCost: false,
    photo: photo('darjeeling', 'The blue toy train on its way to Darjeeling', {
      author: 'Paramanu Sarkar',
      license: 'CC BY-SA 4.0',
      licenseUrl: 'https://creativecommons.org/licenses/by-sa/4.0',
      page: 'https://commons.wikimedia.org/wiki/File:Toy_Train_by_Paramanu_Sarkar_01.jpg',
    }),
  },
  {
    id: 'amritsar',
    name: 'Amritsar',
    state: 'Punjab',
    line: 'The Golden Temple and its free kitchen',
    months: [10, 11, 12, 1, 2, 3],
    kinds: ['temple'],
    isLowCost: true,
    photo: photo('amritsar', 'The Golden Temple in the evening light', {
      author: 'Bernard Gagnon',
      license: 'CC BY-SA 4.0',
      licenseUrl: 'https://creativecommons.org/licenses/by-sa/4.0',
      page: 'https://commons.wikimedia.org/wiki/File:Golden_Temple,_Amritsar_02.jpg',
    }),
  },
  {
    id: 'hampi',
    name: 'Hampi',
    state: 'Karnataka',
    line: 'Ruins of a great kingdom among giant rocks',
    months: [10, 11, 12, 1, 2],
    kinds: ['history', 'temple'],
    isLowCost: true,
    photo: photo('hampi', 'Stone temple halls in Hampi, mirrored in water', {
      author: 'Basavaraj M',
      license: 'CC BY-SA 4.0',
      licenseUrl: 'https://creativecommons.org/licenses/by-sa/4.0',
      page: 'https://commons.wikimedia.org/wiki/File:Hampi_Vitthala_Temple_3465.jpg',
    }),
  },
  {
    id: 'mysuru',
    name: 'Mysuru',
    state: 'Karnataka',
    line: 'A palace of lights, silk and sandalwood',
    months: [9, 10, 11, 12, 1, 2],
    kinds: ['history'],
    isLowCost: false,
    photo: photo('mysuru', 'Mysore Palace lit up at dusk', {
      author: 'Shivamallika',
      license: 'CC BY-SA 4.0',
      licenseUrl: 'https://creativecommons.org/licenses/by-sa/4.0',
      page: 'https://commons.wikimedia.org/wiki/File:Front_side_view_of_Mysore_Palace_at_Dusk.jpg',
    }),
  },
  {
    id: 'leh',
    name: 'Leh',
    state: 'Ladakh',
    line: 'Monasteries and high mountain passes',
    months: [6, 7, 8, 9],
    kinds: ['mountain'],
    isLowCost: false,
    photo: photo('leh', 'Thiksey Monastery on a hill near Leh', {
      author: 'Bernard Gagnon',
      license: 'CC BY-SA 4.0',
      licenseUrl: 'https://creativecommons.org/licenses/by-sa/4.0',
      page: 'https://commons.wikimedia.org/wiki/File:Thiksey_Monastery,_Ladakh_01.jpg',
    }),
  },
]

const OTHER_NAMES: Record<string, string> = {
  banaras: 'varanasi',
  benares: 'varanasi',
  cochin: 'kochi',
  'fort kochi': 'kochi',
  konark: 'puri',
  kashmir: 'srinagar',
  ladakh: 'leh',
  'leh ladakh': 'leh',
  mysore: 'mysuru',
  'north goa': 'goa',
  'south goa': 'goa',
}

/** The place that somebody typed, "Puri" or "Puri, Odisha", if we have a photo of it. */
export function findDestination(text: string | null | undefined): Destination | undefined {
  const name = (text ?? '').split(',')[0].trim().toLowerCase()
  const id = OTHER_NAMES[name] ?? name
  return DESTINATIONS.find((destination) => destination.id === id)
}

export const MONTHS = [
  'January',
  'February',
  'March',
  'April',
  'May',
  'June',
  'July',
  'August',
  'September',
  'October',
  'November',
  'December',
]

/** "October to March" or "March to May, October to November" */
export function seasonText(months: number[]): string {
  const seasons: number[][] = []
  for (const month of months) {
    const season = seasons.at(-1)
    if (season && month === (season[season.length - 1] % 12) + 1) season.push(month)
    else seasons.push([month])
  }
  return seasons
    .map((season) => [...new Set([season[0], season[season.length - 1]])])
    .map((ends) => ends.map((month) => MONTHS[month - 1]).join(' to '))
    .join(', ')
}
