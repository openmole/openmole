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
package org.openmole.gui.plugin.authentication.sshkey

import scala.concurrent.ExecutionContext.Implicits.global
import org.openmole.gui.client.ext.*
import io.github.nguyenyou.webawesome.laminar.*

import scala.concurrent.Future
import scala.scalajs.js.annotation.*
import com.raquo.laminar.api.L.*
import org.openmole.gui.shared.api.*

import scala.scalajs.js

object TopLevelExports:
  @JSExportTopLevel("authentication_sshkey")
  val sshkey = js.Object:
    new org.openmole.gui.plugin.authentication.sshkey.PrivateKeyAuthenticationFactory


class PrivateKeyAuthenticationFactory extends AuthenticationPluginFactory:
  type AuthType = PrivateKeyAuthenticationData

  def sttp = STTPInterpreter()

  def buildEmpty = new PrivateKeyAuthenticationGUI(PrivateKeyAuthenticationData.empty)

  def build(data: AuthType): AuthenticationPlugin[AuthType] = new PrivateKeyAuthenticationGUI(data)

  def name = "Cluster SSH Private key"

  def getData(using basePath: BasePath, notificationAPI: NotificationService): Future[Seq[AuthType]] = sttp.toRequest(PrivateKeyAuthenticationAPI.privateKeyAuthentications)(())

  def remove(data: AuthType)(using basePath: BasePath, notificationAPI: NotificationService) = sttp.toRequest(PrivateKeyAuthenticationAPI.removeAuthentication)(data, true)

  def test(data: AuthType)(using basePath: BasePath, notificationAPI: NotificationService) = sttp.toRequest(PrivateKeyAuthenticationAPI.testAuthentication)(data)

class PrivateKeyAuthenticationGUI(data: PrivateKeyAuthenticationData) extends AuthenticationPlugin[PrivateKeyAuthenticationData] {
  type AuthType = PrivateKeyAuthenticationData

  def sttp = STTPInterpreter()

  val privateKeyUploader = AuthenticationUploaderUI(data.privateKey, data.directory)

  val login = Var(data.login)
  val password = Var(data.password)
  val target = Var(data.target)
  val port = Var(data.port)

  val loginInput = Input(_.label := "Login", _.value <-- login.signal, _.placeholder := "Login", _.marginTop.px(50), _.onInput.mapToValue --> login)()
  val passwordInput = Input(_.label := "Password", _.value <-- password.signal, _.placeholder := "Password", _.marginTop.px(20), _.`typ` := "password", _.passwordToggle := true, _.onInput.mapToValue --> password)()
  val targetInput = Input(_.label := "Target host", _.value <-- target.signal, _.placeholder := "Host", _.marginTop.px(20), _.onInput.mapToValue --> target)()
  val portInput = Input(_.label := "Port", _.value <-- port.signal, _.placeholder := "Port", _.marginTop.px(20), _.onInput.mapToValue --> port)()

  def name = s"${data.login}@${data.target}"

  def panel(using api: ServerAPI, basePath: BasePath, notificationAPI: NotificationService) = div(
    flexColumn,
    privateKeyUploader.view.amend(marginTop.px(50)),
    loginInput,
    passwordInput,
    targetInput,
    portInput
  )

  def save(using basePath: BasePath, notificationAPI: NotificationService) =
    sttp.toRequest(PrivateKeyAuthenticationAPI.removeAuthentication)(data, false).andThen: _ =>
      sttp.toRequest(PrivateKeyAuthenticationAPI.addAuthentication)(PrivateKeyAuthenticationData(
        privateKey = privateKeyUploader.file.now(),
        login = login.now(),
        password = password.now(),
        target = target.now(),
        port = port.now(),
        directory = privateKeyUploader.directory))


}
