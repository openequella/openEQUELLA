/*
 * Licensed to The Apereo Foundation under one or more contributor license
 * agreements. See the NOTICE file distributed with this work for additional
 * information regarding copyright ownership.
 *
 * The Apereo Foundation licenses this file to you under the Apache License,
 * Version 2.0, (the "License"); you may not use this file except in compliance
 * with the License. You may obtain a copy of the License at:
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.tle.web.remoting.soap.cxf;

import com.dytech.edge.exceptions.QuietlyLoggable;
import com.tle.core.guice.Bind;
import com.tle.core.harvester.soap.SoapHarvesterService;
import javax.inject.Inject;
import javax.inject.Singleton;
import javax.servlet.ServletConfig;
import javax.xml.ws.handler.MessageContext.Scope;
import org.apache.cxf.Bus;
import org.apache.cxf.aegis.databinding.AegisDatabinding;
import org.apache.cxf.binding.soap.SoapMessage;
import org.apache.cxf.binding.soap.interceptor.AbstractSoapInterceptor;
import org.apache.cxf.bus.extension.ExtensionManagerBus;
import org.apache.cxf.frontend.ServerFactoryBean;
import org.apache.cxf.interceptor.Fault;
import org.apache.cxf.jaxws.context.WebServiceContextImpl;
import org.apache.cxf.jaxws.context.WrappedMessageContext;
import org.apache.cxf.logging.FaultListener;
import org.apache.cxf.message.Message;
import org.apache.cxf.phase.Phase;
import org.apache.cxf.transport.servlet.CXFNonSpringServlet;
import org.apache.cxf.wsdl.service.factory.ReflectionServiceFactoryBean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * A CXF-based servlet that publishes SOAP/WSDL web services. Since 2026.2, the solely remaining
 * SOAP service is {@link SoapHarvesterService}.
 */
@Bind
@Singleton
public class CXFHandler extends CXFNonSpringServlet {
  private static final long serialVersionUID = 1L;

  private static final Logger LOGGER = LoggerFactory.getLogger(CXFHandler.class.getName());

  private final SoapHarvesterService soapHarvesterService;

  @Inject
  public CXFHandler(SoapHarvesterService soapHarvesterService) {
    this.soapHarvesterService = soapHarvesterService;
  }

  @Override
  protected void loadBus(ServletConfig sc) {
    Thread currentThread = Thread.currentThread();
    ClassLoader oldLoader = currentThread.getContextClassLoader();
    try {
      currentThread.setContextClassLoader(getClass().getClassLoader());
      Bus bus = new ExtensionManagerBus();
      setBus(bus);
      bus.getInInterceptors().add(new WebServiceContextIntercept());
      bus.setProperty("org.apache.cxf.logging.FaultListener", new SoapFaultListener());

      ServerFactoryBean factoryBean = new ServerFactoryBean();
      ReflectionServiceFactoryBean serviceFactory = factoryBean.getServiceFactory();
      serviceFactory.getConfigurations().add(0, new XFireCompatabilityConfiguration());
      serviceFactory.setDataBinding(new AegisDatabinding());
      factoryBean.setBus(bus);
      factoryBean.setServiceClass(SoapHarvesterService.class);
      factoryBean.setServiceBean(soapHarvesterService);
      factoryBean.setAddress("/SoapHarvesterService");
      factoryBean.create();
    } finally {
      currentThread.setContextClassLoader(oldLoader);
    }
  }

  public static class WebServiceContextIntercept extends AbstractSoapInterceptor {

    public WebServiceContextIntercept() {
      super(Phase.USER_PROTOCOL);
    }

    @Override
    public void handleMessage(SoapMessage message) throws Fault {
      WrappedMessageContext ctx = new WrappedMessageContext(message, Scope.APPLICATION);
      WebServiceContextImpl.setMessageContext(ctx);
    }
  }

  public class SoapFaultListener implements FaultListener {
    @Override
    public boolean faultOccurred(Exception exception, String description, Message message) {
      Throwable ex = exception;
      if (exception instanceof Fault) {
        ex = exception.getCause();
      }

      if (ex instanceof QuietlyLoggable) {
        final QuietlyLoggable ql = (QuietlyLoggable) ex;
        if (!ql.isSilent()) {
          if (!ql.isShowStackTrace()) {
            if (ql.isWarnOnly()) {
              LOGGER.warn(description + ": " + ex.getMessage());
            } else {
              LOGGER.error(description + ": " + ex.getMessage());
            }
          } else {
            if (ql.isWarnOnly()) {
              LOGGER.warn(description, ex);
            } else {
              LOGGER.error(description, ex);
            }
          }
        }
      } else if (ex instanceof IllegalArgumentException) {
        LOGGER.warn(ex.getMessage());
      } else {
        LOGGER.error(description, ex);
      }
      return false;
    }
  }
}
