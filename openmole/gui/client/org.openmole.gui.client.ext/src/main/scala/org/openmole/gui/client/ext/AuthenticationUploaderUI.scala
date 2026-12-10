package org.openmole.gui.client.ext

/*
 * Copyright (C) 03/07/15 // mathieu.leclaire@openmole.org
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

import io.github.nguyenyou.webawesome.laminar.*
import org.openmole.gui.client.tool.bootstrapnative.bsn.*
import org.openmole.gui.shared.data.*
import org.scalajs.dom.raw.HTMLInputElement

import scala.concurrent.ExecutionContext.Implicits.global
import com.raquo.laminar.api.L.*
import org.openmole.gui.shared.api.*

object AuthenticationUploaderUI:
  def apply(existingKey: Option[String], directory: SafePath) =
    val up = new AuthenticationUploaderUI(directory)
    up.file.set(existingKey)
    up

class AuthenticationUploaderUI(val directory: SafePath):
  val file: Var[Option[String]] = Var(None)
  val loading: Var[Boolean] = Var(false)

  def view(using api: ServerAPI, path: BasePath) = {
    val certInput =
      ClientUtil.fileInput: ipt =>
        ipt.ref.files.headOption.foreach: f =>
          val to = directory / f.name
          loading.set(true)
          api.upload:
            ipt.ref.files.toSeq.map(f => f -> to)
          .map: _ =>
            loading.set(false)
            file.set(Some(f.name))
            ipt.ref.value = ""

    div(
      certInput,
      child <--
        file.signal.map:
          case Some(f) =>
            Button(
              _.variant.brand, _.cursor.pointer,
              _.color.white, _.fontWeight.bold,
              _.onClick --> { _ => certInput.ref.click() })(f)
          case _ =>
            Button(
              _.variant.neutral, _.appearance.outlined, _.cursor.pointer,
              _.loading <-- loading.signal,
              _.onClick --> { _ => certInput.ref.click() })("No certificate")
    )
  }
