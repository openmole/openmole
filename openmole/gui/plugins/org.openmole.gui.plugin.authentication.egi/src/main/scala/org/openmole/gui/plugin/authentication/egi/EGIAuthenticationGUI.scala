/**
 * Created by Romain Reuillon on 28/11/16.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 *
 */
package org.openmole.gui.plugin.authentication.egi

import scala.concurrent.ExecutionContext.Implicits.global
import org.openmole.gui.client.ext.*
import io.github.nguyenyou.webawesome.laminar.*

import scala.concurrent.Future
import scala.scalajs.js.annotation.*
import com.raquo.laminar.api.L.*
import org.openmole.gui.shared.api.*
import org.openmole.gui.shared.data.ServerFileSystemContext.Authentication
import org.openmole.gui.shared.data.{SafePath, ServerFileSystemContext}

import scala.concurrent.duration.*
import scala.scalajs.js

object TopLevelExports:
  @JSExportTopLevel("authentication_egi")
  val egi = js.Object:
    new org.openmole.gui.plugin.authentication.egi.EGIAuthenticationGUIFactory

class EGIAuthenticationGUIFactory extends AuthenticationPluginFactory:
  type AuthType = EGIAuthenticationData
  def buildEmpty = new EGIAuthenticationGUI
  def build(data: AuthType) = new EGIAuthenticationGUI(data)
  def name = "EGI"

  def sttp = STTPInterpreter()

  def getData(using basePath: BasePath, notificationAPI: NotificationService): Future[Seq[AuthType]] = sttp.toRequest(EGIAuthenticationAPI.egiAuthentications)(())
  def test(data: AuthType)(using BasePath, NotificationService) = sttp.toRequest(EGIAuthenticationAPI.testAuthentication)(data) //.future, warningTimeout = Some(60.second))
  def remove(data: AuthType)(using basePath: BasePath, notificationAPI: NotificationService) = sttp.toRequest(EGIAuthenticationAPI.removeAuthentications)(data, true)

class EGIAuthenticationGUI(data: EGIAuthenticationData = EGIAuthenticationData()) extends AuthenticationPlugin[EGIAuthenticationData]:
  def sttp = STTPInterpreter()

  val password = Var[String](data.password)
  val passwordInput = Input(_.label := "Password", _.value := data.password,  _.typ := "password", _.passwordToggle := true, _.marginTop.px(20), _.placeholder := "Password", _.onInput.mapToValue --> password)()
  val certificateUpload = AuthenticationUploaderUI(data.privateKey.map(_.name), EGIAuthenticationData.directory)
  val vo = Var[String]("")
  val voInput = Input(_.label := "VO name for test", _.value <-- vo.signal, _.placeholder := """vo1,vo2""", _.onInput.mapToValue --> vo, _.marginTop.px(20))()

  def name = "egi.p12"

  def panel(using api: ServerAPI, basePath: BasePath, notificationAPI: NotificationService) =

    div(
      flexColumn,
      certificateUpload.view.amend(marginTop.px(50)),
      passwordInput,
      voInput,
      EventStream.fromFuture(sttp.toRequest(EGIAuthenticationAPI.getVOTests)(()), true) --> Observer[Seq[String]] { v => vo.set(v.mkString(",")) }
    )

  def save(using basePath: BasePath, notificationAPI: NotificationService) =
    def vos =
      vo.now() match
        case "" => Seq()
        case s => s.trim.split(',').map(_.trim).toSeq

    for
      _ <- sttp.toRequest(EGIAuthenticationAPI.removeAuthentications)(data, false)
      _ <- sttp.toRequest(EGIAuthenticationAPI.addAuthentication)(EGIAuthenticationData(password = password.now(), privateKey = certificateUpload.file.now().map(n => EGIAuthenticationData.directory / n)))
      _ <- sttp.toRequest(EGIAuthenticationAPI.setVOTests)(vos)
    yield ()


