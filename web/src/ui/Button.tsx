import type { ButtonHTMLAttributes, ReactNode } from 'react'
import { Link, type LinkProps } from 'react-router'

type Look = { variant?: 'primary' | 'secondary' | 'quiet' | 'danger'; wide?: boolean; children: ReactNode }

const classes = (variant: Look['variant'] = 'primary', wide = false) =>
  `button button-${variant}${wide ? ' button-wide' : ''}`

type ButtonProps = Look & Omit<ButtonHTMLAttributes<HTMLButtonElement>, 'className'> & { busy?: boolean }

/** While busy it stays focusable and ignores presses, so that a double tap never sends anything twice. */
export function Button({ variant, wide, busy = false, onClick, type = 'button', children, ...rest }: ButtonProps) {
  return (
    <button
      {...rest}
      // oxlint-disable-next-line react/button-has-type
      type={type}
      className={classes(variant, wide)}
      aria-disabled={busy || undefined}
      onClick={(event) => {
        if (busy) event.preventDefault()
        else onClick?.(event)
      }}
    >
      {children}
    </button>
  )
}

export function LinkButton({ variant, wide, children, ...rest }: Look & Omit<LinkProps, 'className'>) {
  return (
    <Link {...rest} className={classes(variant, wide)}>
      {children}
    </Link>
  )
}
