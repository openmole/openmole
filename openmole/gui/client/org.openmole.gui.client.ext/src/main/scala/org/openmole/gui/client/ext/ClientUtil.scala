package org.openmole.gui.client.ext

/*
 * Copyright (C) 22/04/15 // mathieu.leclaire@openmole.org
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

import org.scalajs.dom.Event
import com.raquo.laminar.api.L.*
import com.raquo.laminar.codecs.BooleanAsAttrPresenceCodec

import scala.scalajs.js
import scala.scalajs.js.Date

object ClientUtil:
  def longToDate(date: Long) = s"${new Date(date).toLocaleDateString()}, ${new Date(date).toLocaleTimeString()}"

  implicit class TagCollapserOnClickRX(triggerCondition: Signal[Boolean]):
    def expandDiv(inner: HtmlElement, onended: () => Unit = () => {}) =
      val expanded = div(
        cls := "hidden-div",
        cls("expanded") <-- triggerCondition,
        inner
      )

      expanded.ref.addEventListener("transitionend", (e: Event) => {
        onended()
      })
      expanded

  def toJSObject(pluginFactory: GUIPluginFactory) = new js.Object {
    val factory = pluginFactory
  }

  def errorTextArea(content: String) =
    val errorStyle = Seq(height := "400px", padding := "10px", overflowWrap.breakWord, overflow.hidden, width := "100%", border := "0px")
    textArea(errorStyle, content)


  val webkitdirectory = new HtmlAttr[Boolean]("webkitdirectory", BooleanAsAttrPresenceCodec)
  val mozdirectory = new HtmlAttr[Boolean]("mozdirectory", BooleanAsAttrPresenceCodec)

  def fileInput(/*file: Var[Option[String]],*/ todo: Input=> Unit, directory: Boolean = false)(using api: ServerAPI, path: BasePath): Input =

    val ipt: Input =
      input(
        `type` := "file",
        display.none,
        webkitdirectory := directory,
        mozdirectory := directory,
        multiple := true,
      )

    ipt.ref.addEventListener(
      "change",
      (e: org.scalajs.dom.Event) => todo(ipt))

    ipt
