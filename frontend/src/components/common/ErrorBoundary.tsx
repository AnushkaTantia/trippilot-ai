import { RotateCw, Wrench } from 'lucide-react'
import { Component, type ReactNode } from 'react'

import { isOldVersion, reportError } from '../../lib/errorReports'
import { primaryButton, secondaryButton } from '../ui/basics'
import FullPageMessage from './FullPageMessage'

interface Props {
  /** A new value, such as the next address, gives the page another chance. */
  resetKey?: string
  children: ReactNode
}

interface State {
  error: Error | null
  resetKey?: string
}

/** Keeps one broken page from blanking the whole site. */
class ErrorBoundary extends Component<Props, State> {
  state: State = { error: null, resetKey: this.props.resetKey }

  static getDerivedStateFromError(error: unknown): Partial<State> {
    return { error: error instanceof Error ? error : new Error(String(error)) }
  }

  static getDerivedStateFromProps(props: Props, state: State): Partial<State> | null {
    return props.resetKey === state.resetKey ? null : { error: null, resetKey: props.resetKey }
  }

  componentDidCatch(error: unknown) {
    reportError(error)
  }

  render() {
    const { error } = this.state
    if (!error) return this.props.children

    const reload = (
      <button type="button" className={primaryButton} onClick={() => window.location.reload()}>
        Reload the page
      </button>
    )
    if (isOldVersion(error)) {
      return (
        <FullPageMessage
          icon={RotateCw}
          title="This page could not be loaded"
          text="TripPilot may have been updated, or your connection was interrupted. Reload the page to continue."
        >
          {reload}
        </FullPageMessage>
      )
    }
    return (
      <FullPageMessage
        icon={Wrench}
        title="This page stopped working"
        text="Sorry, that is our mistake. Your saved trips are safe."
      >
        {reload}
        <a href="/" className={secondaryButton}>
          Go to the home page
        </a>
        <a href="/contact?topic=PROBLEM" className={secondaryButton}>
          Tell us about it
        </a>
      </FullPageMessage>
    )
  }
}

export default ErrorBoundary
