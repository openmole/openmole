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
package org.openmole.gui.plugin.authentication.sshlogin

import scala.concurrent.ExecutionContext.Implicits.global
import org.openmole.gui.client.ext.*
import io.github.nguyenyou.webawesome.laminar.*
import org.scalajs.dom.HTMLElement
import org.openmole.gui.shared.data.*

import scala.concurrent.Future
import scala.scalajs.js.annotation.*
import com.raquo.laminar.api.L.*
import org.openmole.gui.shared.api.*

import scalajs.js

object TopLevelExports:
  @JSExportTopLevel("authentication_sshlogin")
  val sshlogin = js.Object:
    given LoginAuthenticationServerAPI()
    new org.openmole.gui.plugin.authentication.sshlogin.LoginAuthenticationFactory

class LoginAuthenticationFactory(using api: LoginAuthenticationAPI) extends AuthenticationPluginFactory:
  type AuthType = LoginAuthenticationData

  def buildEmpty = new LoginAuthenticationGUI

  def build(data: AuthType) = new LoginAuthenticationGUI(data)

  def name = "Cluster SSH Login/Password"

  def getData(using basePath: BasePath, notificationAPI: NotificationService): Future[Seq[AuthType]] = api.loginAuthentications()

  def remove(data: AuthType)(using basePath: BasePath, notificationAPI: NotificationService) = api.removeAuthentication(data)

  def test(data: AuthType)(using basePath: BasePath, notificationAPI: NotificationService): Future[Seq[Test]] = api.testAuthentication(data)

class LoginAuthenticationGUI(val data: LoginAuthenticationData = LoginAuthenticationData())(using api: LoginAuthenticationAPI) extends AuthenticationPlugin[LoginAuthenticationData]:
  def name = s"${data.login}@${data.target}"

  val login = Var(data.login)
  val password = Var(data.password)
  val target = Var(data.target)
  val port = Var(data.port)

  val loginInput = Input(_.label := "Login", _.value <-- login.signal, _.placeholder := "Login", _.marginTop.px(50), _.onInput.mapToValue --> login)()
  val passwordInput = Input(_.label := "Password", _.value <-- password.signal, _.placeholder := "Password", _.marginTop.px(20), _.`typ` := "password", _.passwordToggle := true, _.onInput.mapToValue --> password)()
  val targetInput = Input(_.label := "Target host", _.value <-- target.signal, _.placeholder := "Host", _.marginTop.px(20), _.onInput.mapToValue --> target)()
  val portInput = Input(_.label := "Port", _.value <-- port.signal, _.placeholder := "Port", _.marginTop.px(20), _.onInput.mapToValue --> port)()

  def panel(using api: ServerAPI, basePath: BasePath, notificationAPI: NotificationService): HtmlElement = div(
    flexColumn,
    loginInput,
    passwordInput,
    targetInput,
    portInput
  )

  def save(using basePath: BasePath, notificationAPI: NotificationService) =
    for
      _ <- api.removeAuthentication(data)
      _ <- api.addAuthentication(LoginAuthenticationData(login.now(), password.now(), target.now(), port.now()))
    yield ()

