package org.openmole.gui.client.tool

import com.raquo.laminar.api.L.{*, given}
import com.raquo.laminar.codecs.BooleanAsAttrPresenceCodec
import com.raquo.laminar.nodes.ReactiveElement
import org.openmole.gui.client.tool.bootstrapnative
import org.openmole.gui.client.tool.bootstrapnative.Popup.{Bottom, HoverPopup, PopupPosition, PopupType}

object Tools {


  case class MyPopoverBuilder(element: ReactiveElement[org.scalajs.dom.Element],
                              popoverElement: HtmlElement,
                              position: PopupPosition = bootstrapnative.Popup.Right,
                              trigger: PopupType = HoverPopup) {

    private val open = Var(false)

    private def openTrigger = open.update(!_)

    def render = {
      element.amend(
        onClick --> { _ => openTrigger },
        open.signal.expand(
          popoverElement.amend(
            onMouseLeave --> { _ => open.set(false) },
          )
        ))

    }
  }

  // COLLAPSERS
  implicit class TagCollapserOnClick[S <: HtmlElement](trigger: S) {
    def expandOnclick[T <: HtmlElement](inner: T) = {

      val clicked: Var[Boolean] = Var(false)
      div(
        trigger.amend(
          onClick --> { _ =>
            clicked.update(!_)
          }
        ),
        clicked.signal.expand(inner)
      )
    }
  }

  implicit class TTagCollapserWithReactive(r: Signal[Boolean]) {

    def expand(inner: HtmlElement) = {
      div(overflow.hidden,
        transition := "height 300ms",
        height <-- r.map { rr =>
          if (rr) inner.ref.style.height
          else "0px"
        },
        inner
      )
    }
  }

}
